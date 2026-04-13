package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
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
    void storesFailureHistoryForInsufficientBalance() {
        TransferRequest transferRequest = transferRequest(11L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);

        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getTransferRequest()).isSameAs(transferRequest);
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.INSUFFICIENT_BALANCE);
        assertThat(captor.getValue().getFailureMessage()).isEqualTo(ErrorCode.INSUFFICIENT_BALANCE.getDefaultMessage());
    }

    @Test
    void storesDatabaseErrorFailureHistoryWhenUnexpectedDatabaseExceptionOccurs() {
        TransferRequest transferRequest = transferRequest(12L, TransferRequestStatus.PROCESSING);
        DataAccessResourceFailureException exception = new DataAccessResourceFailureException("db failed");

        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.DATABASE_ERROR);
        assertThat(captor.getValue().getFailureMessage()).isEqualTo("db failed");
    }

    @Test
    void storesApplicationErrorFailureHistoryForInternalServerErrorWithoutDatabaseCause() {
        TransferRequest transferRequest = transferRequest(13L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);

        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.APPLICATION_ERROR);
    }

    @Test
    void swallowsFailureHistoryPersistenceException() {
        TransferRequest transferRequest = transferRequest(14L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);
        when(transferFailureRepository.save(any(TransferFailure.class)))
                .thenThrow(new DataAccessResourceFailureException("failure history db failed"));

        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        verify(transferFailureRepository).save(any(TransferFailure.class));
    }

    @Test
    void mapsDatabaseCauseInsideInternalServerErrorToDatabaseError() {
        TransferRequest transferRequest = transferRequest(15L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(
                ErrorCode.INTERNAL_SERVER_ERROR,
                new DataAccessResourceFailureException("db cause")
        );

        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

        ArgumentCaptor<TransferFailure> captor = ArgumentCaptor.forClass(TransferFailure.class);
        verify(transferFailureRepository).save(captor.capture());
        assertThat(captor.getValue().getFailureCode()).isEqualTo(TransferFailureCode.DATABASE_ERROR);
    }

    @Test
    void swallowsUnexpectedApiExceptionFromFailureCodeMapping() {
        TransferRequest transferRequest = transferRequest(16L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.REQUEST_ALREADY_FAILED);

        transferFailureHistoryService.saveFailureHistory(transferRequest, exception);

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
