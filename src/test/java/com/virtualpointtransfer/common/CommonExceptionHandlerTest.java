package com.virtualpointtransfer.common;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class CommonExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ExceptionTriggerController())
                .setControllerAdvice(new CommonExceptionHandler())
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
    }
}
