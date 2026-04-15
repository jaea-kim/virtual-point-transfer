package com.virtualpointtransfer.common;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
    @DisplayName("API 예외가 발생하면 공통 에러 응답을 반환한다")
    void returnsCommonErrorResponseWhenApiExceptionIsThrown() throws Exception {
        // given: 컨트롤러에서 인증 실패에 해당하는 ApiException을 발생시키도록 준비되어 있다.

        // when: API 예외를 발생시키는 엔드포인트를 호출한다.
        mockMvc.perform(get("/test/api-exception"))
                // then: 공통 예외 처리기가 401 상태코드와 UNAUTHORIZED 오류 응답 본문을 반환한다.
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("예상하지 못한 예외가 발생하면 공통 500 에러 응답을 반환한다")
    void returnsCommon500ErrorResponseWhenUnexpectedExceptionIsThrown() throws Exception {
        // given: 컨트롤러에서 처리되지 않은 런타임 예외를 발생시키도록 준비되어 있다.

        // when: 예상하지 못한 예외를 발생시키는 엔드포인트를 호출한다.
        mockMvc.perform(get("/test/unexpected-exception"))
                // then: 공통 예외 처리기가 500 상태코드와 INTERNAL_SERVER_ERROR 응답 본문을 반환한다.
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("잘못된 JSON 요청 본문이 전달되면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenMalformedJsonIsSent() throws Exception {
        // given: JSON 구문이 닫히지 않은 잘못된 요청 본문을 준비한다.
        String malformedJson = "{\"amount\":1000";

        // when: 잘못된 JSON을 request-body 파싱 엔드포인트로 전송한다.
        mockMvc.perform(post("/test/request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedJson))
                // then: 공통 예외 처리기가 400 상태코드와 INVALID_REQUEST 응답 본문을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("요청 본문 타입이 맞지 않으면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenRequestBodyTypeDoesNotMatch() throws Exception {
        // given: amount 필드가 Long이 아닌 문자열로 들어간 요청 본문을 준비한다.
        String invalidTypeJson = "{\"amount\":\"abc\"}";

        // when: 타입이 맞지 않는 JSON을 request-body 파싱 엔드포인트로 전송한다.
        mockMvc.perform(post("/test/request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidTypeJson))
                // then: 공통 예외 처리기가 400 상태코드와 INVALID_REQUEST 응답 본문을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("필수 요청 본문 필드가 없으면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenRequiredRequestBodyFieldIsMissing() throws Exception {
        // given: receiverUserId 필드가 빠진 검증 대상 요청 본문을 준비한다.

        // when: 필수 필드가 누락된 본문을 검증 request-body 엔드포인트로 전송한다.
        mockMvc.perform(post("/test/validated-request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000}"))
                // then: 공통 예외 처리기가 400 상태코드와 INVALID_REQUEST 응답 본문을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("요청 본문 금액이 양수가 아니면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenAmountIsNotPositive() throws Exception {
        // given: amount가 0인 검증 대상 요청 본문을 준비한다.

        // when: 유효하지 않은 금액 본문을 검증 request-body 엔드포인트로 전송한다.
        mockMvc.perform(post("/test/validated-request-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":0}"))
                // then: 공통 예외 처리기가 400 상태코드와 INVALID_REQUEST 응답 본문을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("필수 요청 파라미터가 없으면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenRequiredRequestParameterIsMissing() throws Exception {
        // given: amount 요청 파라미터 없이 호출하는 상황을 만든다.

        // when: 필수 요청 파라미터를 요구하는 엔드포인트를 호출한다.
        mockMvc.perform(get("/test/request-param"))
                // then: 공통 예외 처리기가 400 상태코드와 INVALID_REQUEST 응답 본문을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));
    }

    @Test
    @DisplayName("요청 파라미터 타입이 맞지 않으면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenRequestParameterTypeDoesNotMatch() throws Exception {
        // given: Long으로 변환할 수 없는 amount 요청 파라미터 값을 준비한다.
        String invalidAmount = "abc";

        // when: 타입이 맞지 않는 요청 파라미터와 함께 엔드포인트를 호출한다.
        mockMvc.perform(get("/test/request-param").param("amount", invalidAmount))
                // then: 공통 예외 처리기가 400 상태코드와 INVALID_REQUEST 응답 본문을 반환한다.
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
