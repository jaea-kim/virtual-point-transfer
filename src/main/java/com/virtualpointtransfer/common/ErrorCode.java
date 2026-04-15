package com.virtualpointtransfer.common;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "잘못된 요청입니다."),
    IDEMPOTENCY_KEY_REQUIRED(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_REQUIRED", "멱등성 키는 필수입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "인증에 실패했습니다."),
    RECEIVER_NOT_FOUND(HttpStatus.NOT_FOUND, "RECEIVER_NOT_FOUND", "수신자 사용자를 찾을 수 없습니다."),
    REQUEST_ALREADY_PROCESSING(HttpStatus.CONFLICT, "REQUEST_ALREADY_PROCESSING", "이미 처리 중인 요청입니다."),
    REQUEST_ALREADY_FAILED(HttpStatus.CONFLICT, "REQUEST_ALREADY_FAILED", "이미 실패한 요청입니다. 새 멱등성 키로 다시 요청하세요."),
    CONCURRENCY_CONFLICT(HttpStatus.CONFLICT, "CONCURRENCY_CONFLICT", "동시성 충돌이 발생했습니다."),
    SELF_TRANSFER_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_ENTITY, "SELF_TRANSFER_NOT_ALLOWED", "자기 자신에게 송금할 수 없습니다."),
    INSUFFICIENT_BALANCE(HttpStatus.UNPROCESSABLE_ENTITY, "INSUFFICIENT_BALANCE", "잔액이 부족합니다."),
    IDEMPOTENCY_KEY_PAYLOAD_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, "IDEMPOTENCY_KEY_PAYLOAD_MISMATCH",
            "동일한 멱등성 키로 다른 요청을 보낼 수 없습니다."),
    TRANSFER_AMOUNT_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_ENTITY, "TRANSFER_AMOUNT_LIMIT_EXCEEDED",
            "1회 최대 송금 금액을 초과했습니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "서버 내부 오류가 발생했습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String code, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
