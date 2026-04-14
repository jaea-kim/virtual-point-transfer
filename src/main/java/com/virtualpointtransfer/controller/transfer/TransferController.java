package com.virtualpointtransfer.controller.transfer;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.virtualpointtransfer.auth.AuthenticatedUserResolver;
import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.dto.transfer.TransferHistoryResponse;
import com.virtualpointtransfer.dto.transfer.TransferRequest;
import com.virtualpointtransfer.dto.transfer.TransferResponse;
import com.virtualpointtransfer.service.transfer.TransferHistoryDirection;
import com.virtualpointtransfer.service.transfer.TransferResult;
import com.virtualpointtransfer.service.transfer.TransferResultType;
import com.virtualpointtransfer.service.transfer.TransferService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

@RestController
@Validated
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final AuthenticatedUserResolver authenticatedUserResolver;
    private final TransferService transferService;

    @GetMapping
    public ResponseEntity<TransferHistoryResponse> getTransferHistory(
            @RequestHeader(value = "X-USER-ID", required = false) String xUserId,
            @RequestParam(defaultValue = "ALL") TransferHistoryDirection direction,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        Long userId = authenticatedUserResolver.resolveAuthenticatedUserId(xUserId);

        return ResponseEntity.ok(transferService.getTransferHistory(userId, direction, page, size));
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader(value = "X-USER-ID", required = false) String xUserId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody TransferRequest request
    ) {
        Long senderUserId = authenticatedUserResolver.resolveAuthenticatedUserId(xUserId);
        String validatedIdempotencyKey = validateIdempotencyKey(idempotencyKey);

        TransferResult result = transferService.transfer(senderUserId, request.receiverUserId(),
                request.amount(), validatedIdempotencyKey);

        HttpStatus status = resolveHttpStatus(result);
        return ResponseEntity.status(status).body(TransferResponse.from(result));
    }

    private String validateIdempotencyKey(String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REQUIRED);
        }

        return idempotencyKey;
    }

    private HttpStatus resolveHttpStatus(TransferResult result) {
        return result.resultType() == TransferResultType.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
    }
}
