package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.transfer.Transfer;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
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
            return throwPayloadMismatch(existingRequest, receiverUserId);
        }

        return switch (existingRequest.getStatus()) {
            case COMPLETED -> replayCompletedResult(existingRequest);
            case PROCESSING -> throwRequestAlreadyProcessing(existingRequest);
            case FAILED -> throwRequestAlreadyFailed(existingRequest);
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

    private TransferResult throwRequestAlreadyProcessing(TransferRequest transferRequest) {
        throw new ApiException(ErrorCode.REQUEST_ALREADY_PROCESSING);
    }

    private TransferResult throwRequestAlreadyFailed(TransferRequest transferRequest) {
        //TODO 실패했을 때 이전 실패 이유 반환 + 사용자 원인이 아닌 경우 같은 Key로 재시도 가능
        throw new ApiException(ErrorCode.REQUEST_ALREADY_FAILED);
    }

    private TransferResult throwPayloadMismatch(TransferRequest transferRequest, Long receiverUserId) {
        throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_PAYLOAD_MISMATCH);
    }
}
