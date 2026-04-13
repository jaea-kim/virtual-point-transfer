package com.virtualpointtransfer.domain.transfer;

import java.time.LocalDateTime;
import java.util.Objects;

import com.virtualpointtransfer.domain.user.User;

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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
        name = "transfer_request",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_transfer_request_user_idempotency_key",
                        columnNames = {"user_id", "idempotency_key"})
        })
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_transfer_request_user"))
    private User user;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "receiver_user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_transfer_request_receiver_user"))
    private User receiverUser;

    @Column(nullable = false)
    private Long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferRequestStatus status;

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime updatedAt;

    public static TransferRequest create(User user, String idempotencyKey, User receiverUser,
            Long amount, LocalDateTime requestedAt) {
        TransferRequest transferRequest = new TransferRequest();
        transferRequest.user = user;
        transferRequest.idempotencyKey = idempotencyKey;
        transferRequest.receiverUser = receiverUser;
        transferRequest.amount = amount;
        transferRequest.status = TransferRequestStatus.PROCESSING;
        transferRequest.createdAt = requestedAt;
        transferRequest.updatedAt = requestedAt;
        return transferRequest;
    }

    public boolean hasSamePayload(Long receiverUserId, Long amount) {
        return Objects.equals(this.receiverUser.getId(), receiverUserId)
                && Objects.equals(this.amount, amount);
    }

    public void markCompleted(LocalDateTime processedAt) {
        this.status = TransferRequestStatus.COMPLETED;
        this.updatedAt = processedAt;
    }

    public void markFailed(LocalDateTime processedAt) {
        this.status = TransferRequestStatus.FAILED;
        this.updatedAt = processedAt;
    }
}
