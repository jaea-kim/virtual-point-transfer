package com.virtualpointtransfer.repository.transfer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.virtualpointtransfer.domain.transfer.Transfer;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    Optional<Transfer> findByTransferRequestId(Long transferRequestId);
}
