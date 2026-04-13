package com.virtualpointtransfer.domain.transfer;

import java.time.LocalDateTime;

import com.virtualpointtransfer.domain.wallet.PointWallet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "transfer")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "transfer_request_id",
            nullable = false,
            unique = true,
            foreignKey = @ForeignKey(name = "fk_transfer_transfer_request"))
    private TransferRequest transferRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "sender_wallet_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_transfer_sender_wallet"))
    private PointWallet senderWallet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "receiver_wallet_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_transfer_receiver_wallet"))
    private PointWallet receiverWallet;

    @Column(nullable = false)
    private Long amount;

    @Column(name = "sender_balance_after", nullable = false)
    private Long senderBalanceAfter;

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createdAt;

    public static Transfer create(TransferRequest transferRequest, PointWallet senderWallet, PointWallet receiverWallet,
            Long amount, Long senderBalanceAfter, LocalDateTime createdAt) {
        Transfer transfer = new Transfer();
        transfer.transferRequest = transferRequest;
        transfer.senderWallet = senderWallet;
        transfer.receiverWallet = receiverWallet;
        transfer.amount = amount;
        transfer.senderBalanceAfter = senderBalanceAfter;
        transfer.createdAt = createdAt;
        return transfer;
    }
}
