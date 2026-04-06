package com.virtualpointtransfer.controller.transfer;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.virtualpointtransfer.dto.transfer.TransferRequest;
import com.virtualpointtransfer.dto.transfer.TransferResponse;
import com.virtualpointtransfer.service.transfer.TransferResult;
import com.virtualpointtransfer.service.transfer.TransferResultType;
import com.virtualpointtransfer.service.transfer.TransferService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @Valid @RequestBody TransferRequest request
    ) {
        TransferResult result = transferService.transfer(senderUserId, request.receiverUserId(),
                request.amount(), validatedIdempotencyKey);

        HttpStatus status = resolveHttpStatus(result);
        return ResponseEntity.status(status).body(TransferResponse.from(result));
    }

    private HttpStatus resolveHttpStatus(TransferResult result) {
        return result.resultType() == TransferResultType.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
    }
}
