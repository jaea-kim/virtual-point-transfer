package com.virtualpointtransfer.repository.wallet;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.virtualpointtransfer.domain.wallet.PointWallet;

import jakarta.persistence.LockModeType;

public interface PointWalletRepository extends JpaRepository<PointWallet, Long> {

    @Query("select pointWallet.id from PointWallet pointWallet where pointWallet.user.id = :userId")
    Optional<Long> findWalletIdByUserId(@Param("userId") Long userId);

    @Query("select pointWallet.balance from PointWallet pointWallet where pointWallet.user.id = :userId")
    Optional<Long> findBalanceByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select pointWallet from PointWallet pointWallet where pointWallet.id = :walletId")
    Optional<PointWallet> findLockedById(@Param("walletId") Long walletId);
}
