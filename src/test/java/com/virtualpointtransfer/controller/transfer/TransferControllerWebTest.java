package com.virtualpointtransfer.controller.transfer;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.virtualpointtransfer.auth.AuthenticatedUserResolver;
import com.virtualpointtransfer.common.CommonExceptionHandler;
import com.virtualpointtransfer.repository.user.UserRepository;
import com.virtualpointtransfer.service.transfer.TransferService;

class TransferControllerWebTest {

    private static final String TRANSFER_URL = "/api/transfers";
    private static final String VALID_X_USER_ID = "1";
    private static final String VALID_IDEMPOTENCY_KEY = "idem-key";
    private static final String VALID_REQUEST_BODY = """
            {
              "receiverUserId": 2,
              "amount": 1000
            }
            """;

    private MockMvc mockMvc;
    private UserRepository userRepository;
    private TransferService transferService;

    @BeforeEach
    void setUp() {
        userRepository = org.mockito.Mockito.mock(UserRepository.class);
        transferService = org.mockito.Mockito.mock(TransferService.class);

        AuthenticatedUserResolver authenticatedUserResolver = new AuthenticatedUserResolver(userRepository);
        TransferController transferController = new TransferController(authenticatedUserResolver, transferService);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(transferController)
                .setControllerAdvice(new CommonExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void returnsUnauthorizedWhenXUserIdHeaderIsMissing() throws Exception {
        mockMvc.perform(post(TRANSFER_URL)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    void returnsUnauthorizedWhenXUserIdHeaderIsNotNumeric() throws Exception {
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", "abc")
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(transferService);
        verify(userRepository, never()).existsById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void returnsUnauthorizedWhenUserDoesNotExist() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(false);

        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    void returnsBadRequestWhenIdempotencyKeyHeaderIsMissing() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(true);

        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"))
                .andExpect(jsonPath("$.message").value("멱등성 키는 필수입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    void returnsBadRequestWhenIdempotencyKeyHeaderIsBlank() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(true);

        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"))
                .andExpect(jsonPath("$.message").value("멱등성 키는 필수입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    void returnsInvalidRequestWhenJsonIsMalformed() throws Exception {
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":1000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    void returnsInvalidRequestWhenRequestBodyTypeDoesNotMatch() throws Exception {
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    void returnsInvalidRequestWhenRequiredRequestBodyFieldIsMissing() throws Exception {
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    void returnsInvalidRequestWhenAmountIsNotPositive() throws Exception {
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }
}
