package com.virtualpointtransfer.service.wallet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.repository.wallet.PointWalletRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final PointWalletRepository pointWalletRepository;

    @Transactional(readOnly = true)
    public Long getBalance(Long userId) {
        return pointWalletRepository.findBalanceByUserId(userId)
                .orElseThrow(() -> {
                    log.error("사용자 기준 잔액 조회에 실패했습니다. userId={}", userId);
                    return new ApiException(ErrorCode.INTERNAL_SERVER_ERROR);
                });
    }
}
