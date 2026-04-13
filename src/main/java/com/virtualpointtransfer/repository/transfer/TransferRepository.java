package com.virtualpointtransfer.repository.transfer;

import org.springframework.data.jpa.repository.JpaRepository;

import com.virtualpointtransfer.domain.transfer.Transfer;

public interface TransferRepository extends JpaRepository<Transfer, Long> {
}
