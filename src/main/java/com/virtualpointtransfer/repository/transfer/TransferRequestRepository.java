package com.virtualpointtransfer.repository.transfer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.virtualpointtransfer.domain.transfer.TransferRequest;

public interface TransferRequestRepository extends JpaRepository<TransferRequest, Long> {

    Optional<TransferRequest> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
