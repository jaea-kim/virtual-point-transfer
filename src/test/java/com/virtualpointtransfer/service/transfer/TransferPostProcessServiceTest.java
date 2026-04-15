package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
    @DisplayName("송금 성공 후 요청 상태를 COMPLETED로 저장한다")
    void marksTransferRequestAsCompletedOnSuccess() {
        // given: PROCESSING 상태의 송금 요청을 준비한다.
        TransferRequest transferRequest = transferRequest(10L, TransferRequestStatus.PROCESSING);

        // when: 성공 후처리를 수행한다.
        transferPostProcessService.complete(transferRequest);

        // then: 요청 상태는 COMPLETED로 바뀌고 실패 이력 저장은 호출되지 않는다.
        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.COMPLETED);
        verify(transferRequestRepository).save(transferRequest);
        verify(transferFailureHistoryService, never()).saveFailureHistory(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("송금 실패 후 요청 상태를 FAILED로 저장하고 실패 이력을 남긴다")
    void marksTransferRequestAsFailedAndDelegatesFailureHistorySave() {
        // given: PROCESSING 상태의 송금 요청과 비즈니스 실패 예외를 준비한다.
        TransferRequest transferRequest = transferRequest(11L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);

        // when: 실패 후처리를 수행한다.
        transferPostProcessService.fail(transferRequest, exception);

        // then: 요청 상태는 FAILED로 바뀌고 실패 이력 저장이 위임된다.
        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.FAILED);
        verify(transferRequestRepository).save(transferRequest);
        verify(transferFailureHistoryService).saveFailureHistory(transferRequest, exception);
    }

    @Test
    @DisplayName("FAILED 상태 저장에 실패해도 실패 이력 저장은 계속 시도한다")
    void stillSavesFailureHistoryWhenFailedStatusUpdateFails() {
        // given: 상태 저장 중 예외가 발생하는 송금 요청과 실패 예외를 준비한다.
        TransferRequest transferRequest = transferRequest(12L, TransferRequestStatus.PROCESSING);
        ApiException exception = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);
        doThrow(new IllegalStateException("status update failed"))
                .when(transferRequestRepository).save(transferRequest);

        // when: 실패 후처리를 수행한다.
        transferPostProcessService.fail(transferRequest, exception);

        // then: 상태는 FAILED로 변경되고 실패 이력 저장은 여전히 호출된다.
        assertThat(transferRequest.getStatus()).isEqualTo(TransferRequestStatus.FAILED);
        verify(transferRequestRepository).save(transferRequest);
        verify(transferFailureHistoryService).saveFailureHistory(transferRequest, exception);
    }

    @Test
    @DisplayName("COMPLETED 상태 저장에 실패해도 예외를 외부로 던지지 않는다")
    void swallowsCompletedStatusUpdateFailure() {
        // given: 성공 상태 저장 중 예외가 발생하는 송금 요청을 준비한다.
        TransferRequest transferRequest = transferRequest(13L, TransferRequestStatus.PROCESSING);
        doThrow(new IllegalStateException("status update failed"))
                .when(transferRequestRepository).save(transferRequest);

        // when: 성공 후처리를 수행한다.
        transferPostProcessService.complete(transferRequest);

        // then: 상태는 COMPLETED로 바뀌고 저장 실패 예외는 외부로 전파되지 않는다.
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
