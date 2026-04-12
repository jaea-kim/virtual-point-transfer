package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.domain.transfer.TransferRequestStatus;
import com.virtualpointtransfer.domain.user.User;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;
import com.virtualpointtransfer.repository.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private TransferRequestRepository transferRequestRepository;

    @Mock
    private UserRepository userRepository;

    private TransferService transferService;

    @BeforeEach
    void setUp() {
        transferService = new TransferService(transferRequestRepository, userRepository);
    }

    @Test
    void createsProcessingTransferRequestWhenNoExistingRequestExists() {
        User sender = userReference(1L);
        User receiver = userReference(2L);

        when(userRepository.getReferenceById(1L)).thenReturn(sender);
        when(userRepository.getReferenceById(2L)).thenReturn(receiver);
        when(transferRequestRepository.save(any(TransferRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferRequest createdRequest = transferService.createNewRequest(1L, 2L, 1000L, "idem-key");

        assertThat(createdRequest.getStatus()).isEqualTo(TransferRequestStatus.PROCESSING);
        assertThat(createdRequest.getUser().getId()).isEqualTo(1L);
        assertThat(createdRequest.getReceiverUser().getId()).isEqualTo(2L);
        assertThat(createdRequest.getAmount()).isEqualTo(1000L);
        assertThat(createdRequest.getIdempotencyKey()).isEqualTo("idem-key");

        ArgumentCaptor<TransferRequest> transferRequestCaptor = ArgumentCaptor.forClass(TransferRequest.class);
        verify(transferRequestRepository).save(transferRequestCaptor.capture());
        assertThat(transferRequestCaptor.getValue().getCreatedAt()).isNotNull();
        assertThat(transferRequestCaptor.getValue().getUpdatedAt()).isNotNull();
    }

    @Test
    void findsExistingRequestByUserIdAndIdempotencyKey() {
        TransferRequest existingRequest = transferRequest(10L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));

        Optional<TransferRequest> foundRequest = transferService.findTransferRequest(1L, "idem-key");

        assertThat(foundRequest).containsSame(existingRequest);
    }

    @Test
    void detectsPayloadMismatchUsingReceiverIdAndAmount() {
        TransferRequest existingRequest = transferRequest(13L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);

        boolean payloadMismatch = transferService.isPayloadMismatch(existingRequest, 3L, 2000L);

        assertThat(payloadMismatch).isTrue();
        assertThat(transferService.isPayloadMismatch(existingRequest, 2L, 1000L)).isFalse();
    }

    private TransferRequest transferRequest(
            Long requestId,
            Long userId,
            Long receiverUserId,
            Long amount,
            String idempotencyKey,
            TransferRequestStatus status
    ) {
        TransferRequest transferRequest = TransferRequest.create(
                userReference(userId),
                idempotencyKey,
                userReference(receiverUserId),
                amount,
                LocalDateTime.of(2026, 4, 10, 0, 0)
        );
        setField(transferRequest, "id", requestId);
        setField(transferRequest, "status", status);
        return transferRequest;
    }

    private User userReference(Long id) {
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
