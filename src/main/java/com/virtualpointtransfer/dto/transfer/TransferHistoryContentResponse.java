package com.virtualpointtransfer.dto.transfer;

import java.time.LocalDateTime;

import com.virtualpointtransfer.service.transfer.TransferHistoryDirection;

public record TransferHistoryContentResponse(
        Long transferId,
        TransferHistoryDirection direction,
        Long counterpartyUserId,
        Long amount,
        LocalDateTime transferredAt
) {
}
