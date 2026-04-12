package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;
import com.virtualpointtransfer.repository.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final TransferRequestRepository transferRequestRepository;
    private final UserRepository userRepository;

    @Transactional
    public TransferResult transfer(Long senderUserId, Long receiverUserId, Long amount, String idempotencyKey) {
        Optional<TransferRequest> existingRequest = findTransferRequest(senderUserId, idempotencyKey);
        if (existingRequest.isPresent()) {
            return resolveExistingRequest(existingRequest.get(), receiverUserId, amount);
        }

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
        // TODO wallet 조회/락 획득, sender 차감, receiver 증가, transfer 저장 연결
        // 현재는 미구현 경계 표시용 placeholder로 UnsupportedOperationException을 사용한다.
        throw new UnsupportedOperationException(
                "송금 본체 트랜잭션을 구현할 예정입니다. transferRequestId=" + transferRequest.getId()
        );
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
