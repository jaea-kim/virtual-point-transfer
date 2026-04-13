package com.virtualpointtransfer.service.transfer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.virtualpointtransfer.domain.transfer.Transfer;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.domain.wallet.PointWallet;
import com.virtualpointtransfer.repository.transfer.TransferRepository;
import com.virtualpointtransfer.repository.wallet.PointWalletRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransferExecutionService {

    private final PointWalletRepository pointWalletRepository;
    private final TransferRepository transferRepository;

    @Transactional
    public TransferExecution execute(TransferRequest transferRequest) {
        Long senderUserId = transferRequest.getUser().getId();
        Long receiverUserId = transferRequest.getReceiverUser().getId();
        LocalDateTime executedAt = LocalDateTime.now();
        TransferWallets transferWallets = lockTransferWallets(senderUserId, receiverUserId);
        applyBalanceChanges(transferRequest.getAmount(), transferWallets, executedAt);
        Transfer transfer = saveTransfer(transferRequest, transferWallets, executedAt);

        // TODO transfer_request COMPLETED 전이와 실패 이력 저장은 실제 송금 처리 트랜잭션 밖 후처리로 연결
        return createExecutionResult(transferRequest, transferWallets, transfer);
    }

    private TransferWallets lockTransferWallets(Long senderUserId, Long receiverUserId) {
        Long senderWalletId = findWalletIdByUserId(senderUserId);
        Long receiverWalletId = findWalletIdByUserId(receiverUserId);
        List<Long> orderedWalletIds = Stream.of(senderWalletId, receiverWalletId).sorted().toList();

        PointWallet firstLockedWallet = findLockedWalletById(orderedWalletIds.get(0));
        PointWallet secondLockedWallet = findLockedWalletById(orderedWalletIds.get(1));
        return mapTransferWallets(senderUserId, firstLockedWallet, secondLockedWallet);
    }

    private Long findWalletIdByUserId(Long userId) {
        return pointWalletRepository.findWalletIdByUserId(userId)
                // TODO sender/receiver wallet 미존재를 문서 기준 예외로 매핑
                .orElseThrow(() -> new IllegalStateException("Point wallet was not found for userId=" + userId));
    }

    private PointWallet findLockedWalletById(Long walletId) {
        return pointWalletRepository.findLockedById(walletId)
                // TODO sender/receiver wallet 미존재를 문서 기준 예외로 매핑
                .orElseThrow(() -> new IllegalStateException("Point wallet was not found for walletId=" + walletId));
    }

    private TransferWallets mapTransferWallets(Long senderUserId, PointWallet firstLockedWallet,
            PointWallet secondLockedWallet) {
        if (Objects.equals(firstLockedWallet.getUser().getId(), senderUserId)) {
            return new TransferWallets(firstLockedWallet, secondLockedWallet);
        }
        return new TransferWallets(secondLockedWallet, firstLockedWallet);
    }

    private void applyBalanceChanges(Long amount, TransferWallets transferWallets, LocalDateTime executedAt) {
        transferWallets.senderWallet().debit(amount, executedAt);
        transferWallets.receiverWallet().credit(amount, executedAt);
    }

    private Transfer saveTransfer(TransferRequest transferRequest, TransferWallets transferWallets,
            LocalDateTime executedAt) {
        return transferRepository.save(Transfer.create(
                transferRequest,
                transferWallets.senderWallet(),
                transferWallets.receiverWallet(),
                transferRequest.getAmount(),
                executedAt
        ));
    }

    private TransferExecution createExecutionResult(TransferRequest transferRequest, TransferWallets transferWallets,
            Transfer transfer) {
        return new TransferExecution(
                transfer.getId(),
                transferRequest.getReceiverUser().getId(),
                transferRequest.getAmount(),
                transfer.getCreatedAt(),
                transferWallets.senderWallet().getBalance()
        );
    }

    private record TransferWallets(PointWallet senderWallet, PointWallet receiverWallet) {
    }
}
