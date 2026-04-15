package com.virtualpointtransfer.domain.wallet;

import java.time.LocalDateTime;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "point_wallet")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PointWallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true,
            foreignKey = @ForeignKey(name = "fk_point_wallet_user"))
    private User user;

    @Column(nullable = false)
    private Long balance;

    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime updatedAt;

    public void debit(Long amount, LocalDateTime updatedAt) {
        if (balance < amount) {
            throw new ApiException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        this.balance = Math.subtractExact(balance, amount);
        this.updatedAt = updatedAt;
    }

    public void credit(Long amount, LocalDateTime updatedAt) {
        this.balance = Math.addExact(balance, amount);
        this.updatedAt = updatedAt;
    }
}
