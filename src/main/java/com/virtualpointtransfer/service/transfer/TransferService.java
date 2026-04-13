package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;
import com.virtualpointtransfer.repository.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final TransferRequestRepository transferRequestRepository;
    private final UserRepository userRepository;
    private final TransferExecutionService transferExecutionService;

    public TransferResult transfer(Long senderUserId, Long receiverUserId, Long amount, String idempotencyKey) {
        Optional<TransferRequest> existingRequest = findTransferRequest(senderUserId, idempotencyKey);
        if (existingRequest.isPresent()) {
            return resolveExistingRequest(existingRequest.get(), receiverUserId, amount);
        }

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
        // TODO receiver not found를 API 도메인 예외로 교체한다.
        if (!userRepository.existsById(receiverUserId)) {
            throw new IllegalStateException("수신자 사용자를 찾을 수 없다.");
        }
    }

    private void validateNotSelfTransfer(Long senderUserId, Long receiverUserId) {
        // TODO self transfer를 API 도메인 예외로 교체한다.
        if (Objects.equals(senderUserId, receiverUserId)) {
            throw new IllegalStateException("송금자와 수신자는 달라야한다.");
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
        TransferExecution execution = transferExecutionService.execute(transferRequest);
        return new TransferResult(
                TransferResultType.CREATED,
                execution.transferId(),
                execution.receiverUserId(),
                execution.amount(),
                execution.transferredAt(),
                execution.senderBalanceAfter());
    }

    private TransferResult replayCompletedResult(TransferRequest transferRequest) {
        // TODO COMPLETED 상태의 기존 성공 결과를 재구성해 200 replay 응답 반환
        // 현재는 미구현 경계 표시용 placeholder로 UnsupportedOperationException을 사용한다.
        throw new UnsupportedOperationException(
                "COMPLETED replay 응답을 구현할 예정입니다. transferRequestId=" + transferRequest.getId()
        );
    }

    private TransferResult throwRequestAlreadyProcessing(TransferRequest transferRequest) {
        // TODO PROCESSING 상태를 REQUEST_ALREADY_PROCESSING ApiException으로 연결
        // 현재는 미구현 경계 표시용 placeholder로 UnsupportedOperationException을 사용한다.
        throw new UnsupportedOperationException(
                "PROCESSING 상태 예외 연결을 구현할 예정입니다. transferRequestId=" + transferRequest.getId()
        );
    }

    private TransferResult throwRequestAlreadyFailed(TransferRequest transferRequest) {
        // TODO FAILED 상태를 REQUEST_ALREADY_FAILED ApiException으로 연결
        // 현재는 미구현 경계 표시용 placeholder로 UnsupportedOperationException을 사용한다.
        throw new UnsupportedOperationException(
                "FAILED 상태 예외 연결을 구현할 예정입니다. transferRequestId=" + transferRequest.getId()
        );
    }

    private TransferResult throwPayloadMismatch(TransferRequest transferRequest, Long receiverUserId) {
        // TODO 같은 key의 payload mismatch를 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH ApiException으로 연결
        // 현재는 미구현 경계 표시용 placeholder로 UnsupportedOperationException을 사용한다.
        throw new UnsupportedOperationException(
                "payload mismatch 예외 연결을 구현할 예정입니다. transferRequestId="
                        + transferRequest.getId()
                        + ", receiverUserId="
                        + receiverUserId
        );
    }
}
