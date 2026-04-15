package com.virtualpointtransfer.controller.transfer;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.virtualpointtransfer.auth.AuthenticatedUserResolver;
import com.virtualpointtransfer.common.CommonExceptionHandler;
import com.virtualpointtransfer.repository.user.UserRepository;
import com.virtualpointtransfer.service.transfer.TransferResult;
import com.virtualpointtransfer.service.transfer.TransferResultType;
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
        MappingJackson2HttpMessageConverter jacksonMessageConverter = new MappingJackson2HttpMessageConverter(
                Jackson2ObjectMapperBuilder.json()
                        .modules(new JavaTimeModule())
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                        .build()
        );

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(transferController)
                .setControllerAdvice(new CommonExceptionHandler())
                .setMessageConverters(jacksonMessageConverter)
                .setValidator(validator)
                .build();
    }

    @Test
    @DisplayName("X-USER-ID 헤더가 없으면 인증 실패를 반환한다")
    void returnsUnauthorizedWhenXUserIdHeaderIsMissing() throws Exception {
        // given: 인증 헤더 없이 멱등성 키와 정상 요청 본문만 준비한다.

        // when: 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 인증 실패로 401 상태코드와 UNAUTHORIZED 오류 응답을 반환한다.
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("X-USER-ID 헤더가 숫자가 아니면 인증 실패를 반환한다")
    void returnsUnauthorizedWhenXUserIdHeaderIsNotNumeric() throws Exception {
        // given: 숫자로 변환할 수 없는 X-USER-ID 헤더와 정상 요청 데이터를 준비한다.

        // when: 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", "abc")
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 인증 실패로 401 상태코드와 UNAUTHORIZED 오류 응답을 반환한다.
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(transferService);
        verify(userRepository, never()).existsById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("인증 사용자 정보가 존재하지 않으면 인증 실패를 반환한다")
    void returnsUnauthorizedWhenUserDoesNotExist() throws Exception {
        // given: X-USER-ID는 정상이나 해당 사용자가 존재하지 않도록 준비한다.
        when(userRepository.existsById(1L)).thenReturn(false);

        // when: 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 인증 실패로 401 상태코드와 UNAUTHORIZED 오류 응답을 반환한다.
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    @DisplayName("Idempotency-Key 헤더가 없으면 필수 헤더 오류를 반환한다")
    void returnsBadRequestWhenIdempotencyKeyHeaderIsMissing() throws Exception {
        // given: 인증 사용자는 존재하지만 멱등성 키 헤더 없이 요청하도록 준비한다.
        when(userRepository.existsById(1L)).thenReturn(true);

        // when: 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 400 상태코드와 IDEMPOTENCY_KEY_REQUIRED 오류 응답을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"))
                .andExpect(jsonPath("$.message").value("멱등성 키는 필수입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    @DisplayName("Idempotency-Key 헤더가 공백이면 필수 헤더 오류를 반환한다")
    void returnsBadRequestWhenIdempotencyKeyHeaderIsBlank() throws Exception {
        // given: 인증 사용자는 존재하지만 공백 멱등성 키 헤더로 요청하도록 준비한다.
        when(userRepository.existsById(1L)).thenReturn(true);

        // when: 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 400 상태코드와 IDEMPOTENCY_KEY_REQUIRED 오류 응답을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"))
                .andExpect(jsonPath("$.message").value("멱등성 키는 필수입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    @DisplayName("요청 JSON 형식이 잘못되면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenJsonIsMalformed() throws Exception {
        // given: 닫히지 않은 JSON 본문과 정상 헤더를 준비한다.

        // when: 잘못된 JSON으로 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":1000"))
                // then: 400 상태코드와 INVALID_REQUEST 오류 응답을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("요청 본문 타입이 맞지 않으면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenRequestBodyTypeDoesNotMatch() throws Exception {
        // given: amount 필드가 숫자가 아닌 문자열인 요청 본문을 준비한다.

        // when: 타입이 맞지 않는 본문으로 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":\"abc\"}"))
                // then: 400 상태코드와 INVALID_REQUEST 오류 응답을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("필수 요청 본문 필드가 없으면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenRequiredRequestBodyFieldIsMissing() throws Exception {
        // given: receiverUserId 필드가 빠진 요청 본문을 준비한다.

        // when: 필수 필드가 누락된 본문으로 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000}"))
                // then: 400 상태코드와 INVALID_REQUEST 오류 응답을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("송금 금액이 양수가 아니면 INVALID_REQUEST를 반환한다")
    void returnsInvalidRequestWhenAmountIsNotPositive() throws Exception {
        // given: amount가 0인 요청 본문을 준비한다.

        // when: 유효하지 않은 금액으로 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverUserId\":2,\"amount\":0}"))
                // then: 400 상태코드와 INVALID_REQUEST 오류 응답을 반환한다.
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("첫 송금 성공이면 201 Created와 송금 결과를 반환한다")
    void returnsCreatedForFirstSuccessfulTransfer() throws Exception {
        // given: 인증 사용자가 존재하고 송금 서비스가 신규 성공 결과를 반환하도록 준비한다.
        when(userRepository.existsById(1L)).thenReturn(true);
        when(transferService.transfer(1L, 2L, 1000L, VALID_IDEMPOTENCY_KEY)).thenReturn(new TransferResult(
                TransferResultType.CREATED,
                15L,
                2L,
                1000L,
                LocalDateTime.of(2026, 4, 1, 11, 20, 30),
                9000L
        ));

        // when: 정상 요청으로 송금 API를 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 201 상태코드와 생성된 송금 결과 본문을 반환한다.
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transferId").value(15))
                .andExpect(jsonPath("$.receiverUserId").value(2))
                .andExpect(jsonPath("$.amount").value(1000))
                .andExpect(jsonPath("$.transferredAt").value("2026-04-01T11:20:30"))
                .andExpect(jsonPath("$.balanceAfter").value(9000))
                .andExpect(jsonPath("$.*", hasSize(5)));
    }

    @Test
    @DisplayName("완료된 동일 송금을 재조회하면 200 OK와 기존 성공 결과를 반환한다")
    void returnsOkForCompletedReplayWithSameSuccessPayload() throws Exception {
        // given: 인증 사용자가 존재하고 송금 서비스가 완료 재응답 결과를 반환하도록 준비한다.
        when(userRepository.existsById(1L)).thenReturn(true);
        when(transferService.transfer(1L, 2L, 1000L, VALID_IDEMPOTENCY_KEY)).thenReturn(new TransferResult(
                TransferResultType.COMPLETED_REPLAY,
                15L,
                2L,
                1000L,
                LocalDateTime.of(2026, 4, 1, 11, 20, 30),
                9000L
        ));

        // when: 같은 성공 요청으로 송금 API를 다시 호출한다.
        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                // then: 200 상태코드와 기존 성공 결과 본문을 그대로 반환한다.
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transferId").value(15))
                .andExpect(jsonPath("$.receiverUserId").value(2))
                .andExpect(jsonPath("$.amount").value(1000))
                .andExpect(jsonPath("$.transferredAt").value("2026-04-01T11:20:30"))
                .andExpect(jsonPath("$.balanceAfter").value(9000))
                .andExpect(jsonPath("$.*", hasSize(5)));
    }
}
