package com.virtualpointtransfer.service.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
    @DisplayName("지갑이 있으면 잔액을 반환한다")
    void returnsBalanceWhenWalletExists() {
        // given: 사용자 기준 지갑 잔액이 존재한다.
        when(pointWalletRepository.findBalanceByUserId(1L)).thenReturn(Optional.of(9000L));

        // when: 사용자 잔액을 조회한다.
        Long balance = walletService.getBalance(1L);

        // then: 잔액을 그대로 반환하고 repository 조회를 수행해야 한다.
        assertThat(balance).isEqualTo(9000L);
        verify(pointWalletRepository).findBalanceByUserId(1L);
    }

    @Test
    @DisplayName("지갑이 없으면 잔액 조회는 내부 오류를 던진다")
    void throwsInternalServerErrorWhenWalletDoesNotExist() {
        // given: 사용자 기준 지갑 잔액이 존재하지 않는다.
        when(pointWalletRepository.findBalanceByUserId(1L)).thenReturn(Optional.empty());

        // when: 사용자 잔액을 조회한다.
        assertThatThrownBy(() -> walletService.getBalance(1L))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR);

        // then: INTERNAL_SERVER_ERROR 를 던지고 repository 조회를 수행해야 한다.
        verify(pointWalletRepository).findBalanceByUserId(1L);
    }
}
