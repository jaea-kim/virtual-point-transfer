package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferPostProcessService {

    private final TransferRequestRepository transferRequestRepository;
    private final TransferFailureHistoryService transferFailureHistoryService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(TransferRequest transferRequest) {
        try {
            transferRequest.markCompleted(LocalDateTime.now());
            transferRequestRepository.save(transferRequest);
        } catch (Exception postProcessException) {
            // TODO 성공 후처리 실패로 남은 PROCESSING 상태에 대한 복구/재시도 정책은 후속 범위에서 정리
            log.error(
                    "송금 성공 후 상태 전이 중 오류가 발생했습니다. transferRequestId={}",
                    transferRequest.getId(), postProcessException
            );
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void fail(TransferRequest transferRequest, Exception exception) {
        try {
            transferRequest.markFailed(LocalDateTime.now());
            transferRequestRepository.save(transferRequest);
        } catch (Exception postProcessException) {
            // TODO 실패 후처리 중 상태 전이/실패 이력 불일치에 대한 복구 정책은 후속 범위에서 정리
            log.error(
                    "송금 실패 후 상태 전이 중 오류가 발생했습니다. transferRequestId={}",
                    transferRequest.getId(), postProcessException
            );
        }
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);
    }
}
