package com.virtualpointtransfer.controller.wallet;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.virtualpointtransfer.auth.AuthenticatedUserResolver;
import com.virtualpointtransfer.dto.wallet.WalletBalanceResponse;
import com.virtualpointtransfer.service.wallet.WalletService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final AuthenticatedUserResolver authenticatedUserResolver;
    private final WalletService walletService;

    @GetMapping("/me")
    public ResponseEntity<WalletBalanceResponse> getMyWallet(
            @RequestHeader(value = "X-USER-ID", required = false) String xUserId
    ) {
        Long authenticatedUserId = authenticatedUserResolver.resolveAuthenticatedUserId(xUserId);
        Long balance = walletService.getBalance(authenticatedUserId);

        return ResponseEntity.ok(new WalletBalanceResponse(balance));
    }
}
