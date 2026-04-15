package com.virtualpointtransfer.repository.transfer;

import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

import com.virtualpointtransfer.domain.transfer.Transfer;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    Optional<Transfer> findByTransferRequestId(Long transferRequestId);

    Slice<Transfer> findBySenderWalletUserIdOrReceiverWalletUserId(Long senderUserId, Long receiverUserId,
            Pageable pageable);

    Slice<Transfer> findBySenderWalletUserId(Long senderUserId, Pageable pageable);

    Slice<Transfer> findByReceiverWalletUserId(Long receiverUserId, Pageable pageable);
}
