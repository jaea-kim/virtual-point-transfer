package com.virtualpointtransfer.controller.wallet;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.virtualpointtransfer.auth.AuthenticatedUserResolver;
import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.CommonExceptionHandler;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.repository.user.UserRepository;
import com.virtualpointtransfer.service.wallet.WalletService;

class WalletControllerWebTest {

    private static final String WALLET_ME_URL = "/api/wallets/me";
    private static final String VALID_X_USER_ID = "1";

    private MockMvc mockMvc;
    private UserRepository userRepository;
    private WalletService walletService;

    @BeforeEach
    void setUp() {
        userRepository = org.mockito.Mockito.mock(UserRepository.class);
        walletService = org.mockito.Mockito.mock(WalletService.class);

        AuthenticatedUserResolver authenticatedUserResolver = new AuthenticatedUserResolver(userRepository);
        WalletController walletController = new WalletController(authenticatedUserResolver, walletService);

        mockMvc = MockMvcBuilders.standaloneSetup(walletController)
                .setControllerAdvice(new CommonExceptionHandler())
                .build();
    }

    @Test
    void returnsUnauthorizedWhenXUserIdHeaderIsMissing() throws Exception {
        mockMvc.perform(get(WALLET_ME_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, walletService);
    }

    @Test
    void returnsUnauthorizedWhenXUserIdHeaderIsNotNumeric() throws Exception {
        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(walletService);
        verify(userRepository, never()).existsById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void returnsUnauthorizedWhenUserDoesNotExist() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(false);

        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(walletService);
    }

    @Test
    void returnsOkWithBalanceForAuthenticatedUser() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(true);
        when(walletService.getBalance(1L)).thenReturn(9000L);

        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(9000))
                .andExpect(jsonPath("$.*", hasSize(1)));

        verify(userRepository).existsById(1L);
        verify(walletService).getBalance(1L);
    }

    @Test
    void returnsInternalServerErrorWhenWalletLookupFails() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(true);
        when(walletService.getBalance(1L)).thenThrow(new ApiException(ErrorCode.INTERNAL_SERVER_ERROR));

        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verify(walletService).getBalance(1L);
    }
}
