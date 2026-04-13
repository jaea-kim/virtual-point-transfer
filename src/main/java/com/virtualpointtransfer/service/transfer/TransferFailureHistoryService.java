package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.domain.transfer.TransferFailure;
import com.virtualpointtransfer.domain.transfer.TransferFailureCode;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.repository.transfer.TransferFailureRepository;

import jakarta.persistence.PersistenceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferFailureHistoryService {

    private final TransferFailureRepository transferFailureRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveFailureHistory(TransferRequest transferRequest, Exception exception) {
        try {
            TransferFailure transferFailure = TransferFailure.create(transferRequest, mapFailureCode(exception),
                    resolveFailureMessage(exception), LocalDateTime.now());
            transferFailureRepository.save(transferFailure);
            log.warn(
                    "송금 실패 이력을 저장했습니다. transferRequestId={}, failureCode={}",
                    transferRequest.getId(), transferFailure.getFailureCode()
            );
        } catch (Exception postProcessException) {
            log.error(
                    "송금 실패 이력 저장 중 오류가 발생했습니다. transferRequestId={}",
                    transferRequest.getId(), postProcessException
            );
        }
    }

    TransferFailureCode mapFailureCode(Exception exception) {
        if (exception instanceof ApiException apiException) {
            return mapApiFailureCode(apiException);
        }

        if (isPersistenceLayerException(exception)) {
            return TransferFailureCode.DATABASE_ERROR;
        }
        return TransferFailureCode.APPLICATION_ERROR;
    }

    private TransferFailureCode mapApiFailureCode(ApiException apiException) {
        return switch (apiException.getErrorCode()) {
            case INSUFFICIENT_BALANCE -> TransferFailureCode.INSUFFICIENT_BALANCE;
            case CONCURRENCY_CONFLICT -> TransferFailureCode.CONCURRENCY_CONFLICT;
            case INTERNAL_SERVER_ERROR -> mapInternalFailureCode(apiException);
            default -> throw new IllegalStateException(
                    "실패 이력 저장 대상이 아닌 ApiException 입니다. errorCode=" + apiException.getErrorCode().getCode()
            );
        };
    }

    // DATABASE_ERROR: DB 접근/영속성 계층 실패
    // APPLICATION_ERROR: DB 실패를 제외한 내부 애플리케이션 실패 또는 데이터 불일치
    private TransferFailureCode mapInternalFailureCode(ApiException apiException) {
        if (isPersistenceLayerException(apiException.getCause())) {
            return TransferFailureCode.DATABASE_ERROR;
        }
        return TransferFailureCode.APPLICATION_ERROR;
    }

    private boolean isPersistenceLayerException(Throwable throwable) {
        return throwable instanceof DataAccessException || throwable instanceof PersistenceException;
    }

    private String resolveFailureMessage(Exception exception) {
        if (exception instanceof ApiException apiException) {
            return apiException.getErrorCode().getDefaultMessage();
        }
        return Objects.requireNonNullElse(exception.getMessage(), exception.getClass().getSimpleName());
    }
}
