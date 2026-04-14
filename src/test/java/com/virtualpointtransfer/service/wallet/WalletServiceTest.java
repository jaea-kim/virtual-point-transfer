package com.virtualpointtransfer.service.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.repository.wallet.PointWalletRepository;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private PointWalletRepository pointWalletRepository;

    private WalletService walletService;

    @BeforeEach
    void setUp() {
        walletService = new WalletService(pointWalletRepository);
    }

    @Test
    void returnsBalanceWhenWalletExists() {
        when(pointWalletRepository.findBalanceByUserId(1L)).thenReturn(Optional.of(9000L));

        Long balance = walletService.getBalance(1L);

        assertThat(balance).isEqualTo(9000L);
        verify(pointWalletRepository).findBalanceByUserId(1L);
    }

    @Test
    void throwsInternalServerErrorWhenWalletDoesNotExist() {
        when(pointWalletRepository.findBalanceByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletService.getBalance(1L))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR);

        verify(pointWalletRepository).findBalanceByUserId(1L);
    }
}
