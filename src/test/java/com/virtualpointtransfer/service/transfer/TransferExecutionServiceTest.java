package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.transfer.Transfer;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.domain.user.User;
import com.virtualpointtransfer.domain.wallet.PointWallet;
import com.virtualpointtransfer.repository.transfer.TransferRepository;
import com.virtualpointtransfer.repository.wallet.PointWalletRepository;

@ExtendWith(MockitoExtension.class)
class TransferExecutionServiceTest {

    @Mock
    private PointWalletRepository pointWalletRepository;

    @Mock
    private TransferRepository transferRepository;

    private TransferExecutionService transferExecutionService;

    @BeforeEach
    void setUp() {
        transferExecutionService = new TransferExecutionService(pointWalletRepository, transferRepository);
    }

    @Test
    void locksWalletsInAscendingWalletIdOrderAndPersistsTransfer() {
        TransferRequest transferRequest = transferRequest(10L, 5L, 2L, 1000L);
        PointWallet senderWallet = wallet(202L, 5L, 5000L);
        PointWallet receiverWallet = wallet(101L, 2L, 3000L);

        when(pointWalletRepository.findWalletIdByUserId(5L)).thenReturn(Optional.of(202L));
        when(pointWalletRepository.findWalletIdByUserId(2L)).thenReturn(Optional.of(101L));
        when(pointWalletRepository.findLockedById(101L)).thenReturn(Optional.of(receiverWallet));
        when(pointWalletRepository.findLockedById(202L)).thenReturn(Optional.of(senderWallet));
        when(transferRepository.save(any(Transfer.class)))
                .thenAnswer(invocation -> {
                    Transfer transfer = invocation.getArgument(0);
                    setField(transfer, "id", 999L);
                    return transfer;
                });

        TransferExecution execution = transferExecutionService.execute(transferRequest);

        InOrder inOrder = inOrder(pointWalletRepository);
        inOrder.verify(pointWalletRepository).findWalletIdByUserId(5L);
        inOrder.verify(pointWalletRepository).findWalletIdByUserId(2L);
        inOrder.verify(pointWalletRepository).findLockedById(101L);
        inOrder.verify(pointWalletRepository).findLockedById(202L);

        assertThat(senderWallet.getBalance()).isEqualTo(4000L);
        assertThat(receiverWallet.getBalance()).isEqualTo(4000L);
        assertThat(execution.transferId()).isEqualTo(999L);
        assertThat(execution.receiverUserId()).isEqualTo(2L);
        assertThat(execution.amount()).isEqualTo(1000L);
        assertThat(execution.senderBalanceAfter()).isEqualTo(4000L);

        ArgumentCaptor<Transfer> transferCaptor = ArgumentCaptor.forClass(Transfer.class);
        verify(transferRepository).save(transferCaptor.capture());
        assertThat(transferCaptor.getValue().getSenderBalanceAfter()).isEqualTo(4000L);
    }

    @Test
    void throwsInsufficientBalanceApiExceptionWhenSenderBalanceIsTooLow() {
        TransferRequest transferRequest = transferRequest(11L, 5L, 2L, 6000L);
        PointWallet senderWallet = wallet(202L, 5L, 5000L);
        PointWallet receiverWallet = wallet(101L, 2L, 3000L);

        when(pointWalletRepository.findWalletIdByUserId(5L)).thenReturn(Optional.of(202L));
        when(pointWalletRepository.findWalletIdByUserId(2L)).thenReturn(Optional.of(101L));
        when(pointWalletRepository.findLockedById(101L)).thenReturn(Optional.of(receiverWallet));
        when(pointWalletRepository.findLockedById(202L)).thenReturn(Optional.of(senderWallet));

        assertThatThrownBy(() -> transferExecutionService.execute(transferRequest))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INSUFFICIENT_BALANCE);
    }

    @Test
    void mapsLockAcquisitionFailureToConcurrencyConflict() {
        TransferRequest transferRequest = transferRequest(12L, 5L, 2L, 1000L);

        when(pointWalletRepository.findWalletIdByUserId(5L)).thenReturn(Optional.of(202L));
        when(pointWalletRepository.findWalletIdByUserId(2L)).thenReturn(Optional.of(101L));
        when(pointWalletRepository.findLockedById(101L)).thenThrow(new CannotAcquireLockException("lock failed"));

        assertThatThrownBy(() -> transferExecutionService.execute(transferRequest))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CONCURRENCY_CONFLICT);
    }

    @Test
    void mapsMissingWalletToInternalServerError() {
        TransferRequest transferRequest = transferRequest(13L, 5L, 2L, 1000L);

        when(pointWalletRepository.findWalletIdByUserId(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferExecutionService.execute(transferRequest))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR);
    }

    private TransferRequest transferRequest(Long requestId, Long senderUserId, Long receiverUserId, Long amount) {
        TransferRequest transferRequest = TransferRequest.create(
                user(senderUserId),
                "idem-key",
                user(receiverUserId),
                amount,
                LocalDateTime.of(2026, 4, 13, 10, 0)
        );
        setField(transferRequest, "id", requestId);
        return transferRequest;
    }

    private PointWallet wallet(Long walletId, Long userId, Long balance) {
        PointWallet wallet = instantiate(PointWallet.class);
        setField(wallet, "id", walletId);
        setField(wallet, "user", user(userId));
        setField(wallet, "balance", balance);
        setField(wallet, "createdAt", LocalDateTime.of(2026, 4, 1, 0, 0));
        setField(wallet, "updatedAt", LocalDateTime.of(2026, 4, 1, 0, 0));
        return wallet;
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
