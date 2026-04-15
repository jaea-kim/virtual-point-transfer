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
import org.junit.jupiter.api.DisplayName;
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
    @DisplayName("X-USER-ID 헤더가 없으면 잔액 조회는 401을 반환한다")
    void returnsUnauthorizedWhenXUserIdHeaderIsMissing() throws Exception {
        // given: 인증 헤더가 없다.

        // when: GET /api/wallets/me 를 호출한다.
        mockMvc.perform(get(WALLET_ME_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 401 UNAUTHORIZED 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, walletService);
    }

    @Test
    @DisplayName("X-USER-ID 헤더가 숫자가 아니면 잔액 조회는 401을 반환한다")
    void returnsUnauthorizedWhenXUserIdHeaderIsNotNumeric() throws Exception {
        // given: X-USER-ID 헤더가 숫자가 아니다.

        // when: GET /api/wallets/me 를 호출한다.
        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 401 UNAUTHORIZED 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(walletService);
        verify(userRepository, never()).existsById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("인증 사용자 정보가 없으면 잔액 조회는 401을 반환한다")
    void returnsUnauthorizedWhenUserDoesNotExist() throws Exception {
        // given: 인증 헤더는 있지만 해당 사용자가 존재하지 않는다.
        when(userRepository.existsById(1L)).thenReturn(false);

        // when: GET /api/wallets/me 를 호출한다.
        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 401 UNAUTHORIZED 로 처리되고 잔액 조회 서비스는 호출되지 않아야 한다.
        verify(userRepository).existsById(1L);
        verifyNoInteractions(walletService);
    }

    @Test
    @DisplayName("인증된 사용자의 잔액 조회는 balance를 반환한다")
    void returnsOkWithBalanceForAuthenticatedUser() throws Exception {
        // given: 인증된 사용자의 지갑 잔액이 존재한다.
        when(userRepository.existsById(1L)).thenReturn(true);
        when(walletService.getBalance(1L)).thenReturn(9000L);

        // when: GET /api/wallets/me 를 호출한다.
        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(9000))
                .andExpect(jsonPath("$.*", hasSize(1)));

        // then: 200 OK 와 balance 필드만 포함한 응답을 반환해야 한다.
        verify(userRepository).existsById(1L);
        verify(walletService).getBalance(1L);
    }

    @Test
    @DisplayName("잔액 조회 중 내부 오류가 발생하면 500을 반환한다")
    void returnsInternalServerErrorWhenWalletLookupFails() throws Exception {
        // given: 인증은 성공했지만 잔액 조회 서비스가 내부 오류를 던진다.
        when(userRepository.existsById(1L)).thenReturn(true);
        when(walletService.getBalance(1L)).thenThrow(new ApiException(ErrorCode.INTERNAL_SERVER_ERROR));

        // when: GET /api/wallets/me 를 호출한다.
        mockMvc.perform(get(WALLET_ME_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 500 INTERNAL_SERVER_ERROR 와 공통 에러 응답 구조를 반환해야 한다.
        verify(userRepository).existsById(1L);
        verify(walletService).getBalance(1L);
    }
}
