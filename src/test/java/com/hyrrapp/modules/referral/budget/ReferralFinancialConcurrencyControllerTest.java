package com.hyrrapp.modules.referral.budget;

import com.hyrrapp.modules.referral.budget.controller.ReferralFinancialConcurrencyController;
import com.hyrrapp.modules.referral.budget.dto.ReferralConcurrencyDiagnosticsDto;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialConcurrencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralFinancialConcurrencyControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralFinancialConcurrencyService concurrencyService;

    @InjectMocks
    private ReferralFinancialConcurrencyController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("1. Get concurrency diagnostics returns diagnostics DTO")
    void testGetDiagnostics() throws Exception {
        ReferralConcurrencyDiagnosticsDto dto = ReferralConcurrencyDiagnosticsDto.builder()
                .totalPessimisticLocksAcquired(15L)
                .totalOptimisticConflictsDetected(2L)
                .totalOptimisticRetriesSucceeded(2L)
                .totalOptimisticRetriesExhausted(0L)
                .totalDeadlocksSuppressed(1L)
                .totalIdempotencyReplays(5L)
                .totalConcurrentTransitionsBlocked(1L)
                .conflictsByType(Map.of("OPTIMISTIC_LOCK_CONFLICT", 2L))
                .recentConflicts(List.of())
                .build();

        when(concurrencyService.getDiagnostics()).thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/concurrency/diagnostics")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalPessimisticLocksAcquired").value(15))
                .andExpect(jsonPath("$.data.totalOptimisticConflictsDetected").value(2))
                .andExpect(jsonPath("$.data.totalIdempotencyReplays").value(5));
    }

    @Test
    @DisplayName("2. Reset diagnostics invokes service reset")
    void testResetDiagnostics() throws Exception {
        mockMvc.perform(post("/api/v1/referral/concurrency/diagnostics/reset")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("OK"));

        verify(concurrencyService).resetDiagnostics();
    }
}
