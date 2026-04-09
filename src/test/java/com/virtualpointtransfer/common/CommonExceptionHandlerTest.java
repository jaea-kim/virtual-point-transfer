package com.virtualpointtransfer.common;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

class CommonExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new ExceptionTriggerController())
                .setControllerAdvice(new CommonExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void returnsCommonErrorResponseWhenApiExceptionIsThrown() throws Exception {
        mockMvc.perform(get("/test/api-exception"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsCommon500ErrorResponseWhenUnexpectedExceptionIsThrown() throws Exception {
        mockMvc.perform(get("/test/unexpected-exception"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsInvalidRequestWhenMalformedJsonIsSent() throws Exception {
        mockMvc.perform(post("/test/request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsInvalidRequestWhenRequestBodyTypeDoesNotMatch() throws Exception {
        mockMvc.perform(post("/test/request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsInvalidRequestWhenRequiredRequestBodyFieldIsMissing() throws Exception {
        mockMvc.perform(post("/test/validated-request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsInvalidRequestWhenAmountIsNotPositive() throws Exception {
        mockMvc.perform(post("/test/validated-request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsInvalidRequestWhenRequiredRequestParameterIsMissing() throws Exception {
        mockMvc.perform(get("/test/request-param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    void returnsInvalidRequestWhenRequestParameterTypeDoesNotMatch() throws Exception {
        mockMvc.perform(get("/test/request-param").param("amount", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @RestController
    static class ExceptionTriggerController {

        @GetMapping("/test/api-exception")
        ResponseEntity<Void> throwApiException() {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }

        @GetMapping("/test/unexpected-exception")
        ResponseEntity<Void> throwUnexpectedException() {
            throw new IllegalStateException("unexpected");
        }

        @PostMapping("/test/request-body")
        ResponseEntity<Void> parseRequestBody(@RequestBody RequestPayload requestPayload) {
            return ResponseEntity.ok().build();
        }

        @PostMapping("/test/validated-request-body")
        ResponseEntity<Void> parseValidatedRequestBody(@Valid @RequestBody ValidatedRequestPayload requestPayload) {
            return ResponseEntity.ok().build();
        }

        @GetMapping("/test/request-param")
        ResponseEntity<Void> parseRequestParameter(@RequestParam Long amount) {
            return ResponseEntity.ok().build();
        }
    }

    static class RequestPayload {
        private Long amount;

        public Long getAmount() {
            return amount;
        }

        public void setAmount(Long amount) {
            this.amount = amount;
        }
    }

    static class ValidatedRequestPayload {
        @NotNull
        private Long receiverUserId;

        @NotNull
        @Positive
        private Long amount;

        public Long getReceiverUserId() {
            return receiverUserId;
        }

        public void setReceiverUserId(Long receiverUserId) {
            this.receiverUserId = receiverUserId;
        }

        public Long getAmount() {
            return amount;
        }

        public void setAmount(Long amount) {
            this.amount = amount;
        }
    }
}
