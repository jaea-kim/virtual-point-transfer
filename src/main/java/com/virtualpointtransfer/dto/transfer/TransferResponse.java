package com.virtualpointtransfer.dto.transfer;

import java.time.LocalDateTime;

import com.virtualpointtransfer.service.transfer.TransferResult;

public record TransferResponse(Long transferId, Long receiverUserId, Long amount,
                               LocalDateTime transferredAt, Long balanceAfter
) {
    public static TransferResponse from(TransferResult result) {
        return new TransferResponse(result.transferId(), result.receiverUserId(), result.amount(),
                result.transferredAt(), result.balanceAfter());
    }
}
