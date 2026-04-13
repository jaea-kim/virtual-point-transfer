package com.virtualpointtransfer.repository.transfer;

import org.springframework.data.jpa.repository.JpaRepository;

import com.virtualpointtransfer.domain.transfer.TransferFailure;

public interface TransferFailureRepository extends JpaRepository<TransferFailure, Long> {
}
