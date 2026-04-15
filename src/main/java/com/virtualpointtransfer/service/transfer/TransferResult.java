package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;

public record TransferResult(
        TransferResultType resultType,
        Long transferId,
        Long receiverUserId,
        Long amount,
        LocalDateTime transferredAt,
        Long balanceAfter
) {
}
