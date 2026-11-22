package com.hyrrapp.modules.telemetry.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.telemetry.dto.ClientErrorReportRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("TelemetryController Tests")
class TelemetryControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        TelemetryController controller = new TelemetryController();
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("POST /api/v1/telemetry/errors - accepts valid error report and returns 200 OK")
    void shouldAcceptValidErrorReport() throws Exception {
        ClientErrorReportRequest request = new ClientErrorReportRequest(
                "TypeError: Cannot read properties of undefined",
                "/app/onboarding",
                500,
                "corr-test-1234",
                "component stack trace here",
                "2026-11-21T18:08:41.472Z",
                "Mozilla/5.0 Chrome/120.0"
        );

        mockMvc.perform(post("/api/v1/telemetry/errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Error report received"));
    }

    @Test
    @DisplayName("POST /api/v1/telemetry/errors - accepts error report with multi-line stack trace in correlationId")
    void shouldAcceptLongStackTraceInCorrelationId() throws Exception {
        String longStack = "\n    at zb (http://localhost:8080/assets/index-Fyc62vK-.js:683:328727)\n"
                + "    at ZN (http://localhost:8080/assets/index-Fyc62vK-.js:60:4323)\n"
                + "    at c1 (http://localhost:8080/assets/index-Fyc62vK-.js:60:8502)\n"
                + "    at gA (http://localhost:8080/assets/index-Fyc62vK-.js:684:411338)\n"
                + "    at div (<anonymous>)\n"
                + "    at yA (http://localhost:8080/assets/index-Fyc62vK-.js:684:427299)\n"
                + "    at e3 (http://localhost:8080/assets/index-Fyc62vK-.js:683:93857)\n";

        ClientErrorReportRequest request = new ClientErrorReportRequest(
                "TypeError: Cannot read properties of undefined",
                "/company-verification",
                500,
                longStack,
                longStack,
                "2026-11-22T00:17:31.406Z",
                "Mozilla/5.0"
        );

        mockMvc.perform(post("/api/v1/telemetry/errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/telemetry/errors - accepts error report with minimal required fields")
    void shouldAcceptMinimalErrorReport() throws Exception {
        ClientErrorReportRequest request = new ClientErrorReportRequest(
                "ChunkLoadError: Loading chunk failed",
                "/login",
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/telemetry/errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/telemetry/errors - rejects blank message with 400 Bad Request")
    void shouldRejectBlankMessage() throws Exception {
        ClientErrorReportRequest request = new ClientErrorReportRequest(
                "",
                "/app/dashboard",
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/telemetry/errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/telemetry/errors - rejects blank pathname with 400 Bad Request")
    void shouldRejectBlankPathname() throws Exception {
        ClientErrorReportRequest request = new ClientErrorReportRequest(
                "Some error message",
                "",
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/telemetry/errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
