package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.domain.transfer.TransferRequestStatus;
import com.virtualpointtransfer.domain.user.User;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;

@ExtendWith(MockitoExtension.class)
class TransferPostProcessServiceTest {

    @Mock
    private TransferRequestRepository transferRequestRepository;

    @Mock
    private TransferFailureHistoryService transferFailureHistoryService;

    private TransferPostProcessService transferPostProcessService;

    @BeforeEach
    void setUp() {
        transferPostProcessService = new TransferPostProcessService(
                transferRequestRepository,
                transferFailureHistoryService
        );
    }

    @Test
    void marksTransferRequestAsCompletedOnSuccess() {
        TransferRequest transferRequest = transferRequest(10L, TransferRequestStatus.PROCESSING);

        transferPostProcessService.complete(transferRequest);

        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.COMPLETED);
        verify(transferRequestRepository).save(transferRequest);
        verify(transferFailureHistoryService, never()).saveFailureHistory(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void marksTransferRequestAsFailedAndDelegatesFailureHistorySave() {
        TransferRequest transferRequest = transferRequest(11L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);

        transferPostProcessService.fail(transferRequest, exception);

        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.FAILED);
        verify(transferRequestRepository).save(transferRequest);
        verify(transferFailureHistoryService).saveFailureHistory(transferRequest, exception);
    }

    @Test
    void stillSavesFailureHistoryWhenFailedStatusUpdateFails() {
        TransferRequest transferRequest = transferRequest(12L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);
        doThrow(new IllegalStateException("status update failed"))
                .when(transferRequestRepository).save(transferRequest);

        transferPostProcessService.fail(transferRequest, exception);

        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.FAILED);
        verify(transferRequestRepository).save(transferRequest);
        verify(transferFailureHistoryService).saveFailureHistory(transferRequest, exception);
    }

    @Test
    void swallowsCompletedStatusUpdateFailure() {
        TransferRequest transferRequest = transferRequest(13L, TransferRequestStatus.PROCESSING);
        doThrow(new IllegalStateException("status update failed"))
                .when(transferRequestRepository).save(transferRequest);

        transferPostProcessService.complete(transferRequest);

        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.COMPLETED);
        verify(transferRequestRepository).save(transferRequest);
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
