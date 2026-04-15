package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;

public record TransferExecution(
        Long transferId,
        Long receiverUserId,
        Long amount,
        LocalDateTime transferredAt,
        Long senderBalanceAfter
) {
}
