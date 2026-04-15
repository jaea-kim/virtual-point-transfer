package com.virtualpointtransfer.controller.transfer;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.virtualpointtransfer.auth.AuthenticatedUserResolver;
import com.virtualpointtransfer.common.CommonExceptionHandler;
import com.virtualpointtransfer.dto.transfer.TransferHistoryContentResponse;
import com.virtualpointtransfer.dto.transfer.TransferHistoryResponse;
import com.virtualpointtransfer.repository.user.UserRepository;
import com.virtualpointtransfer.service.transfer.TransferHistoryDirection;
import com.virtualpointtransfer.service.transfer.TransferResult;
import com.virtualpointtransfer.service.transfer.TransferResultType;
import com.virtualpointtransfer.service.transfer.TransferService;

@WebMvcTest(TransferController.class)
@Import({AuthenticatedUserResolver.class, CommonExceptionHandler.class})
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

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TransferService transferService;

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
    @DisplayName("X-USER-ID 헤더가 없으면 송금 이력 조회는 401을 반환한다")
    void returnsUnauthorizedWhenXUserIdHeaderIsMissingForGetTransferHistory() throws Exception {
        // given: 인증 헤더가 없다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 401 UNAUTHORIZED 와 공통 에러 응답 구조를 반환해야 한다.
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
    @DisplayName("X-USER-ID 헤더가 숫자가 아니면 송금 이력 조회는 401을 반환한다")
    void returnsUnauthorizedWhenXUserIdHeaderIsNotNumericForGetTransferHistory() throws Exception {
        // given: X-USER-ID 헤더가 숫자가 아니다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 401 UNAUTHORIZED 와 공통 에러 응답 구조를 반환해야 한다.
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
    @DisplayName("인증 사용자 정보가 없으면 송금 이력 조회는 401을 반환한다")
    void returnsUnauthorizedWhenUserDoesNotExistForGetTransferHistory() throws Exception {
        // given: 인증 헤더는 있지만 해당 사용자가 존재하지 않는다.
        when(userRepository.existsById(1L)).thenReturn(false);

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("인증에 실패했습니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 401 UNAUTHORIZED 로 처리되고 조회 서비스는 호출되지 않아야 한다.
        verify(userRepository).existsById(1L);
        verifyNoInteractions(transferService);
    }

    @Test
    @DisplayName("쿼리 파라미터가 없으면 기본값으로 전체 송금 이력을 조회한다")
    void returnsOkWithDefaultParametersWhenGetTransferHistoryQueryParametersAreOmitted() throws Exception {
        // given: 기본 direction/page/size 에 해당하는 조회 결과가 존재한다.
        when(userRepository.existsById(1L)).thenReturn(true);
        when(transferService.getTransferHistory(1L, TransferHistoryDirection.ALL, 0, 20))
                .thenReturn(new TransferHistoryResponse(List.of(
                        new TransferHistoryContentResponse(
                                15L,
                                TransferHistoryDirection.SENT,
                                2L,
                                1000L,
                                LocalDateTime.of(2026, 4, 1, 11, 20, 30)
                        )
                ), 0, 20, false));

        // when: 쿼리 파라미터 없이 GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].transferId").value(15))
                .andExpect(jsonPath("$.content[0].direction").value("SENT"))
                .andExpect(jsonPath("$.content[0].counterpartyUserId").value(2))
                .andExpect(jsonPath("$.content[0].amount").value(1000))
                .andExpect(jsonPath("$.content[0].transferredAt").value("2026-04-01T11:20:30"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.*", hasSize(4)));

        // then: 기본값 ALL / 0 / 20 이 적용된 정상 응답 구조를 반환해야 한다.
        verify(userRepository).existsById(1L);
        verify(transferService).getTransferHistory(1L, TransferHistoryDirection.ALL, 0, 20);
    }

    @Test
    @DisplayName("송금 이력이 없으면 빈 목록으로 조회한다")
    void returnsOkWithEmptyContentWhenTransferHistoryDoesNotExist() throws Exception {
        // given: direction=SENT 조건의 조회 결과가 비어 있다.
        when(userRepository.existsById(1L)).thenReturn(true);
        when(transferService.getTransferHistory(1L, TransferHistoryDirection.SENT, 0, 20))
                .thenReturn(new TransferHistoryResponse(List.of(), 0, 20, false));

        // when: GET /api/transfers?direction=SENT 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("direction", "SENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.*", hasSize(4)));

        // then: 빈 content 와 hasNext=false 를 포함한 정상 응답 구조를 반환해야 한다.
        verify(userRepository).existsById(1L);
        verify(transferService).getTransferHistory(1L, TransferHistoryDirection.SENT, 0, 20);
    }

    @Test
    @DisplayName("허용되지 않은 direction 값이면 송금 이력 조회는 400을 반환한다")
    void returnsInvalidRequestWhenDirectionIsInvalidForGetTransferHistory() throws Exception {
        // given: direction 파라미터가 허용된 enum 값이 아니다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("direction", "INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 400 INVALID_REQUEST 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("page가 숫자가 아니면 송금 이력 조회는 400을 반환한다")
    void returnsInvalidRequestWhenPageTypeDoesNotMatchForGetTransferHistory() throws Exception {
        // given: page 파라미터가 숫자로 변환될 수 없다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 400 INVALID_REQUEST 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("page가 0보다 작으면 송금 이력 조회는 400을 반환한다")
    void returnsInvalidRequestWhenPageIsNegativeForGetTransferHistory() throws Exception {
        // given: page 파라미터가 0 미만이다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 400 INVALID_REQUEST 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("size가 숫자가 아니면 송금 이력 조회는 400을 반환한다")
    void returnsInvalidRequestWhenSizeTypeDoesNotMatchForGetTransferHistory() throws Exception {
        // given: size 파라미터가 숫자로 변환될 수 없다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("size", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 400 INVALID_REQUEST 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("size가 1보다 작으면 송금 이력 조회는 400을 반환한다")
    void returnsInvalidRequestWhenSizeIsZeroForGetTransferHistory() throws Exception {
        // given: size 파라미터가 허용 범위(1 이상)를 벗어난다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 400 INVALID_REQUEST 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, transferService);
    }

    @Test
    @DisplayName("size가 100을 초과하면 송금 이력 조회는 400을 반환한다")
    void returnsInvalidRequestWhenSizeExceedsMaximumForGetTransferHistory() throws Exception {
        // given: size 파라미터가 허용 범위(100 이하)를 초과한다.

        // when: GET /api/transfers 를 호출한다.
        mockMvc.perform(get(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("잘못된 요청입니다."))
                .andExpect(jsonPath("$.*", hasSize(2)));

        // then: 400 INVALID_REQUEST 와 공통 에러 응답 구조를 반환해야 한다.
        verifyNoInteractions(userRepository, transferService);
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

    @Test
    void returnsCreatedForFirstSuccessfulTransfer() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(true);
        when(transferService.transfer(1L, 2L, 1000L, VALID_IDEMPOTENCY_KEY)).thenReturn(new TransferResult(
                TransferResultType.CREATED,
                15L,
                2L,
                1000L,
                LocalDateTime.of(2026, 4, 1, 11, 20, 30),
                9000L
        ));

        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transferId").value(15))
                .andExpect(jsonPath("$.receiverUserId").value(2))
                .andExpect(jsonPath("$.amount").value(1000))
                .andExpect(jsonPath("$.transferredAt").value("2026-04-01T11:20:30"))
                .andExpect(jsonPath("$.balanceAfter").value(9000))
                .andExpect(jsonPath("$.*", hasSize(5)));
    }

    @Test
    void returnsOkForCompletedReplayWithSameSuccessPayload() throws Exception {
        when(userRepository.existsById(1L)).thenReturn(true);
        when(transferService.transfer(1L, 2L, 1000L, VALID_IDEMPOTENCY_KEY)).thenReturn(new TransferResult(
                TransferResultType.COMPLETED_REPLAY,
                15L,
                2L,
                1000L,
                LocalDateTime.of(2026, 4, 1, 11, 20, 30),
                9000L
        ));

        mockMvc.perform(post(TRANSFER_URL)
                        .header("X-USER-ID", VALID_X_USER_ID)
                        .header("Idempotency-Key", VALID_IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transferId").value(15))
                .andExpect(jsonPath("$.receiverUserId").value(2))
                .andExpect(jsonPath("$.amount").value(1000))
                .andExpect(jsonPath("$.transferredAt").value("2026-04-01T11:20:30"))
                .andExpect(jsonPath("$.balanceAfter").value(9000))
                .andExpect(jsonPath("$.*", hasSize(5)));
    }
}
