package com.virtualpointtransfer.dto.transfer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferRequest(
        @NotNull(message = "수신자 ID는 필수 항목입니다.")
        Long receiverUserId,

        @NotNull(message = "송금 금액은 필수 항목입니다.")
        @Positive(message = "송금 금액은 0보다 커야 합니다.")
        Long amount
) {
}
