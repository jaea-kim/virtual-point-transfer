package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.transfer.Transfer;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.dto.transfer.TransferHistoryContentResponse;
import com.virtualpointtransfer.dto.transfer.TransferHistoryResponse;
import com.virtualpointtransfer.repository.transfer.TransferRepository;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;
import com.virtualpointtransfer.repository.user.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferService {

    private static final long MAX_TRANSFER_AMOUNT = 100_000L;

    private final TransferRequestRepository transferRequestRepository;
    private final TransferRepository transferRepository;
    private final UserRepository userRepository;
    private final TransferExecutionService transferExecutionService;
    private final TransferPostProcessService transferPostProcessService;

    @Transactional(readOnly = true)
    public TransferHistoryResponse getTransferHistory(Long userId, TransferHistoryDirection direction,
            int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Slice<Transfer> transferSlice = findTransferHistory(userId, direction, pageable);
        List<TransferHistoryContentResponse> content = transferSlice.getContent().stream()
                .map(transfer -> toTransferHistoryContentResponse(userId, transfer))
                .toList();

        return new TransferHistoryResponse(content, page, size, transferSlice.hasNext());
    }

    public TransferResult transfer(Long senderUserId, Long receiverUserId, Long amount, String idempotencyKey) {
        Optional<TransferRequest> existingRequest = findTransferRequest(senderUserId, idempotencyKey);
        if (existingRequest.isPresent()) {
            return resolveExistingRequest(existingRequest.get(), receiverUserId, amount);
        }

        validateTransferAmount(amount);
        validateTransferParticipants(senderUserId, receiverUserId);
        TransferRequest newRequest = createNewRequest(senderUserId, receiverUserId, amount, idempotencyKey);
        return executeTransfer(newRequest);
    }

    Optional<TransferRequest> findTransferRequest(Long senderUserId, String idempotencyKey) {
        return transferRequestRepository.findByUserIdAndIdempotencyKey(senderUserId, idempotencyKey);
    }

    TransferRequest createNewRequest(Long senderUserId, Long receiverUserId, Long amount, String idempotencyKey
    ) {
        TransferRequest newRequest = TransferRequest.create(
                userRepository.getReferenceById(senderUserId),
                idempotencyKey,
                userRepository.getReferenceById(receiverUserId),
                amount,
                LocalDateTime.now()
        );

        return transferRequestRepository.save(newRequest);
    }

    private void validateTransferParticipants(Long senderUserId, Long receiverUserId) {
        validateNotSelfTransfer(senderUserId, receiverUserId);
        ensureReceiverExists(receiverUserId);
    }

    private void ensureReceiverExists(Long receiverUserId) {
        if (!userRepository.existsById(receiverUserId)) {
            throw new ApiException(ErrorCode.RECEIVER_NOT_FOUND);
        }
    }

    private void validateNotSelfTransfer(Long senderUserId, Long receiverUserId) {
        if (Objects.equals(senderUserId, receiverUserId)) {
            throw new ApiException(ErrorCode.SELF_TRANSFER_NOT_ALLOWED);
        }
    }

    private void validateTransferAmount(Long amount) {
        if (amount > MAX_TRANSFER_AMOUNT) {
            throw new ApiException(ErrorCode.TRANSFER_AMOUNT_LIMIT_EXCEEDED);
        }
    }

    private TransferResult resolveExistingRequest(TransferRequest existingRequest, Long receiverUserId, Long amount) {
        if (isPayloadMismatch(existingRequest, receiverUserId, amount)) {
            return throwPayloadMismatch();
        }

        return switch (existingRequest.getStatus()) {
            case COMPLETED -> replayCompletedResult(existingRequest);
            case PROCESSING -> throwRequestAlreadyProcessing();
            case FAILED -> throwRequestAlreadyFailed();
        };
    }

    boolean isPayloadMismatch(TransferRequest transferRequest, Long receiverUserId, Long amount) {
        return !transferRequest.hasSamePayload(receiverUserId, amount);
    }

    private TransferResult executeTransfer(TransferRequest transferRequest) {
        TransferExecution execution;
        try {
            execution = transferExecutionService.execute(transferRequest);
        } catch (Exception exception) {
            if (!(exception instanceof ApiException)) {
                log.error(
                        "송금 실행 중 처리되지 않은 예외가 발생했습니다. transferRequestId={}, senderUserId={}, receiverUserId={}",
                        transferRequest.getId(), transferRequest.getUser().getId(),
                        transferRequest.getReceiverUser().getId(), exception);
            }
            transferPostProcessService.fail(transferRequest, exception);
            throw exception;
        }

        transferPostProcessService.complete(transferRequest);
        return new TransferResult(
                TransferResultType.CREATED,
                execution.transferId(),
                execution.receiverUserId(),
                execution.amount(),
                execution.transferredAt(),
                execution.senderBalanceAfter());
    }

    private TransferResult replayCompletedResult(TransferRequest transferRequest) {
        Transfer completedTransfer = transferRepository.findByTransferRequestId(transferRequest.getId())
                .orElseThrow(() -> {
                    log.error("COMPLETED 요청에 대응하는 transfer 이력이 없습니다. transferRequestId={}", transferRequest.getId());
                    return new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);
                });

        return new TransferResult(
                TransferResultType.COMPLETED_REPLAY,
                completedTransfer.getId(),
                transferRequest.getReceiverUser().getId(),
                completedTransfer.getAmount(),
                completedTransfer.getCreatedAt(),
                completedTransfer.getSenderBalanceAfter()
        );
    }

    private TransferResult throwRequestAlreadyProcessing() {
        throw new ApiException(ErrorCode.REQUEST_ALREADY_PROCESSING);
    }

    private TransferResult throwRequestAlreadyFailed() {
        //TODO 실패했을 때 이전 실패 이유 반환 + 사용자 원인이 아닌 경우 같은 Key로 재시도 가능
        throw new ApiException(ErrorCode.REQUEST_ALREADY_FAILED);
    }

    private TransferResult throwPayloadMismatch() {
        throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_PAYLOAD_MISMATCH);
    }

    private Slice<Transfer> findTransferHistory(Long userId, TransferHistoryDirection direction, Pageable pageable) {
        return switch (direction) {
            case ALL -> transferRepository.findBySenderWalletUserIdOrReceiverWalletUserId(userId, userId, pageable);
            case SENT -> transferRepository.findBySenderWalletUserId(userId, pageable);
            case RECEIVED -> transferRepository.findByReceiverWalletUserId(userId, pageable);
        };
    }

    private TransferHistoryContentResponse toTransferHistoryContentResponse(Long userId, Transfer transfer) {
        Long senderUserId = transfer.getSenderWallet().getUser().getId();
        Long receiverUserId = transfer.getReceiverWallet().getUser().getId();

        if (Objects.equals(senderUserId, userId)) {
            return new TransferHistoryContentResponse(
                    transfer.getId(),
                    TransferHistoryDirection.SENT,
                    receiverUserId,
                    transfer.getAmount(),
                    transfer.getCreatedAt()
            );
        }

        if (Objects.equals(receiverUserId, userId)) {
            return new TransferHistoryContentResponse(
                    transfer.getId(),
                    TransferHistoryDirection.RECEIVED,
                    senderUserId,
                    transfer.getAmount(),
                    transfer.getCreatedAt()
            );
        }

        log.error("사용자와 무관한 송금 이력이 반환되었습니다. userId={}, transferId={}", userId, transfer.getId());
        throw new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);
    }
}
