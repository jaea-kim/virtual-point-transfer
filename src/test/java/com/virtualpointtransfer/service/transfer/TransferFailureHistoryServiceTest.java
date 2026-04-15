package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.transfer.TransferFailure;
import com.virtualpointtransfer.domain.transfer.TransferFailureCode;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.domain.transfer.TransferRequestStatus;
import com.virtualpointtransfer.domain.user.User;
import com.virtualpointtransfer.repository.transfer.TransferFailureRepository;

@ExtendWith(MockitoExtension.class)
class TransferFailureHistoryServiceTest {

    @Mock
    private TransferFailureRepository transferFailureRepository;

    private TransferFailureHistoryService transferFailureHistoryService;

    @BeforeEach
    void setUp() {
        transferFailureHistoryService = new TransferFailureHistoryService(transferFailureRepository);
    }

    @Test
    @DisplayName("잔액 부족 실패는 INSUFFICIENT_BALANCE 이력으로 저장한다")
    void storesFailureHistoryForInsufficientBalance() {
        // given: PROCESSING 상태의 송금 요청과 잔액 부족 예외를 준비한다.
        TransferRequest transferRequest = transferRequest(11L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);

        // when: 실패 이력을 저장한다.
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        // then: 실패 이력에는 요청 정보와 INSUFFICIENT_BALANCE 코드가 기록된다.
        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getTransferRequest()).isSameAs(transferRequest);
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.INSUFFICIENT_BALANCE);
        assertThat(captor.getValue().getFailureMessage()).isEqualTo(ErrorCode.INSUFFICIENT_BALANCE.getDefaultMessage());
    }

    @Test
    @DisplayName("예상치 못한 DB 예외는 DATABASE_ERROR 이력으로 저장한다")
    void storesDatabaseErrorFailureHistoryWhenUnexpectedDatabaseExceptionOccurs() {
        // given: PROCESSING 상태의 송금 요청과 DB 접근 실패 예외를 준비한다.
        TransferRequest transferRequest = transferRequest(12L, TransferRequestStatus.PROCESSING);
        DataAccessResourceFailureException exception = new DataAccessResourceFailureException("db failed");

        // when: 실패 이력을 저장한다.
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        // then: 실패 이력은 DATABASE_ERROR 코드와 원본 메시지를 기록한다.
        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.DATABASE_ERROR);
        assertThat(captor.getValue().getFailureMessage()).isEqualTo("db failed");
    }

    @Test
    @DisplayName("DB 원인이 없는 내부 오류는 APPLICATION_ERROR 이력으로 저장한다")
    void storesApplicationErrorFailureHistoryForInternalServerErrorWithoutDatabaseCause() {
        // given: PROCESSING 상태의 송금 요청과 일반 INTERNAL_SERVER_ERROR 예외를 준비한다.
        TransferRequest transferRequest = transferRequest(13L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);

        // when: 실패 이력을 저장한다.
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        // then: 실패 이력은 APPLICATION_ERROR 코드로 저장된다.
        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.APPLICATION_ERROR);
    }

    @Test
    @DisplayName("실패 이력 저장 자체가 실패해도 예외를 외부로 던지지 않는다")
    void swallowsFailureHistoryPersistenceException() {
        // given: 실패 이력 저장 시 DB 예외가 발생하도록 준비한다.
        TransferRequest transferRequest = transferRequest(14L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);
        when(transferFailureRepository.save(any(TransferFailure.class)))
                .thenThrow(new DataAccessResourceFailureException("failure history db failed"));

        // when: 실패 이력을 저장한다.
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        // then: 저장 시도는 수행되지만 예외는 외부로 전파되지 않는다.
        verify(transferFailureRepository).save(any(TransferFailure.class));
    }

    @Test
    @DisplayName("내부 오류의 원인이 DB 예외면 DATABASE_ERROR 이력으로 저장한다")
    void mapsDatabaseCauseInsideInternalServerErrorToDatabaseError() {
        // given: 원인 예외로 DB 접근 실패를 가진 INTERNAL_SERVER_ERROR를 준비한다.
        TransferRequest transferRequest = transferRequest(15L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(
                ErrorCode.INTERNAL_SERVER_ERROR,
                new DataAccessResourceFailureException("db cause")
        );

        // when: 실패 이력을 저장한다.
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        // then: 실패 이력은 DATABASE_ERROR 코드로 매핑된다.
        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.DATABASE_ERROR);
    }

    @Test
    @DisplayName("실패 이력 저장 대상이 아닌 ApiException은 저장을 건너뛴다")
    void swallowsUnexpectedApiExceptionFromFailureCodeMapping() {
        // given: 실패 이력 저장 대상이 아닌 REQUEST_ALREADY_FAILED 예외를 준비한다.
        TransferRequest transferRequest = transferRequest(16L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.REQUEST_ALREADY_FAILED);

        // when: 실패 이력을 저장한다.
        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        // then: 저장 대상이 아니므로 실패 이력 저장은 호출되지 않는다.
        verify(transferFailureRepository, never()).save(any());
    }

    private TransferRequest transferRequest(Long requestId, TransferRequestStatus status) {
        TransferRequest transferRequest = TransferRequest.create(
                user(1L),
                "idem-key",
                user(2L),
                1000L,
                LocalDateTime.of(2026, 4, 10, 0, 0)
        );
        setField(transferRequest, "id", requestId);
        setField(transferRequest, "status", status);
        return transferRequest;
    }

    private User user(Long id) {
        User user = instantiate(User.class);
        setField(user, "id", id);
        return user;
    }

    private <T> T instantiate(Class<T> type) {
        try {
            java.lang.reflect.Constructor<T> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("테스트 객체 생성에 실패했습니다.", exception);
        }
    }

    private void setField(Object target, String fieldName, Object value) {
        try {
            java.lang.reflect.Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("테스트 필드 설정에 실패했습니다.", exception);
        }
    }
}
