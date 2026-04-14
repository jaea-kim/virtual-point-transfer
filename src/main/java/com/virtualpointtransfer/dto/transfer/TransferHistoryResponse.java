package com.virtualpointtransfer.dto.transfer;

import java.util.List;

public record TransferHistoryResponse(
        List<TransferHistoryContentResponse> content,
        int page,
        int size,
        boolean hasNext
) {
}
