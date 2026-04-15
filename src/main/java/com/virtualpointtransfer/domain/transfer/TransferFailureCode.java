package com.virtualpointtransfer.domain.transfer;

public enum TransferFailureCode {
    INSUFFICIENT_BALANCE,
    CONCURRENCY_CONFLICT,
    DATABASE_ERROR,
    APPLICATION_ERROR
}
