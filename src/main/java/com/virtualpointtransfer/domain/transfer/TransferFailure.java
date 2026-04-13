package com.virtualpointtransfer.domain.transfer;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "transfer_failure")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferFailure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "transfer_request_id",
            nullable = false,
            unique = true,
            foreignKey = @ForeignKey(name = "fk_transfer_failure_transfer_request"))
    private TransferRequest transferRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_code", nullable = false, length = 50)
    private TransferFailureCode failureCode;

    @Column(name = "failure_message", nullable = false, length = 255)
    private String failureMessage;

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createdAt;

    public static TransferFailure create(TransferRequest transferRequest, TransferFailureCode failureCode,
            String failureMessage, LocalDateTime createdAt) {
        TransferFailure transferFailure = new TransferFailure();
        transferFailure.transferRequest = transferRequest;
        transferFailure.failureCode = failureCode;
        transferFailure.failureMessage = failureMessage;
        transferFailure.createdAt = createdAt;
        return transferFailure;
    }
}
