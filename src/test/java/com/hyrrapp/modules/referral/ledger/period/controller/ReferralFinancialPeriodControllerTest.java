package com.hyrrapp.modules.referral.ledger.period.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.ledger.period.dto.*;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodType;
import com.hyrrapp.modules.referral.ledger.period.enums.HistoricalVerificationOutcome;
import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import com.hyrrapp.modules.referral.ledger.period.service.ReferralFinancialPeriodService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralFinancialPeriodControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralFinancialPeriodService periodService;

    @InjectMocks
    private ReferralFinancialPeriodController controller;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final Long companyId = 100L;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("Controller: createFinancialPeriod returns 200 with created period")
    void testCreateFinancialPeriod() throws Exception {
        CreateFinancialPeriodRequest req = CreateFinancialPeriodRequest.builder()
                .companyId(companyId)
                .periodName("November 2026")
                .periodType(FinancialPeriodType.MONTHLY)
                .periodStart(LocalDateTime.of(2026, 11, 1, 0, 0))
                .periodEnd(LocalDateTime.of(2026, 11, 30, 23, 59, 59))
                .currency("USD")
                .build();

        FinancialPeriodDto dto = FinancialPeriodDto.builder()
                .id(1L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .periodName("November 2026")
                .status(FinancialPeriodStatus.OPEN)
                .currency("USD")
                .build();

        when(periodService.createFinancialPeriod(any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral-financial-periods")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.periodReference").value("FPER-2026-11"))
                .andExpect(jsonPath("$.data.status").value("OPEN"));
    }

    @Test
    @DisplayName("Controller: closeFinancialPeriod returns 200 with finalized snapshot")
    void testCloseFinancialPeriod() throws Exception {
        CloseFinancialPeriodRequest req = CloseFinancialPeriodRequest.builder()
                .closingNotes("Closing Nov 2026")
                .build();

        LedgerPeriodSnapshotDto snapDto = LedgerPeriodSnapshotDto.builder()
                .id(10L)
                .snapshotReference("LSNAP-10")
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .snapshotVersion(1)
                .status(LedgerSnapshotStatus.FINALIZED)
                .closingTotalDebit(new BigDecimal("3000.0000"))
                .closingTotalCredit(new BigDecimal("3000.0000"))
                .integrityHash("sha256-hash-10")
                .build();

        when(periodService.closeFinancialPeriod(eq("FPER-2026-11"), any(), any())).thenReturn(snapDto);

        mockMvc.perform(post("/api/v1/referral-financial-periods/FPER-2026-11/close")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.snapshotReference").value("LSNAP-10"))
                .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }

    @Test
    @DisplayName("Controller: reopenFinancialPeriod returns 200 with REOPENED status")
    void testReopenFinancialPeriod() throws Exception {
        ReopenFinancialPeriodRequest req = ReopenFinancialPeriodRequest.builder()
                .reopenReason("Authorized adjustment")
                .authorizationReference("AUTH-101")
                .build();

        FinancialPeriodDto dto = FinancialPeriodDto.builder()
                .id(1L)
                .periodReference("FPER-2026-11")
                .status(FinancialPeriodStatus.REOPENED)
                .build();

        when(periodService.reopenFinancialPeriod(eq("FPER-2026-11"), any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral-financial-periods/FPER-2026-11/reopen")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REOPENED"));
    }

    @Test
    @DisplayName("Controller: verifyHistoricalBalance returns 200 with VERIFIED outcome")
    void testVerifyHistoricalBalance() throws Exception {
        HistoricalBalanceVerificationDto verDto = HistoricalBalanceVerificationDto.builder()
                .id(20L)
                .verificationReference("HVER-20")
                .periodReference("FPER-2026-11")
                .outcome(HistoricalVerificationOutcome.VERIFIED)
                .hashMatches(true)
                .balancesMatch(true)
                .build();

        when(periodService.verifyHistoricalBalance(eq("FPER-2026-11"), any(), any())).thenReturn(verDto);

        mockMvc.perform(post("/api/v1/referral-financial-periods/FPER-2026-11/verify-historical-balance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.outcome").value("VERIFIED"))
                .andExpect(jsonPath("$.data.hashMatches").value(true));
    }

    @Test
    @DisplayName("Controller: getPeriodByReference and searchPeriods return 200")
    void testGetAndSearchPeriods() throws Exception {
        FinancialPeriodDto dto = FinancialPeriodDto.builder()
                .id(1L)
                .periodReference("FPER-2026-11")
                .companyId(companyId)
                .status(FinancialPeriodStatus.CLOSED)
                .build();

        when(periodService.getPeriodByReference(eq("FPER-2026-11"), any())).thenReturn(dto);
        when(periodService.searchPeriods(eq(companyId), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referral-financial-periods/FPER-2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodReference").value("FPER-2026-11"));

        mockMvc.perform(get("/api/v1/referral-financial-periods?companyId=100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].periodReference").value("FPER-2026-11"));
    }

    @Test
    @DisplayName("Controller: snapshot, verification, and audit log query endpoints return 200")
    void testSnapshotsVerificationsAndAuditLogsEndpoints() throws Exception {
        LedgerPeriodSnapshotDto snapDto = LedgerPeriodSnapshotDto.builder()
                .id(10L)
                .snapshotReference("LSNAP-10")
                .periodReference("FPER-2026-11")
                .status(LedgerSnapshotStatus.FINALIZED)
                .build();

        HistoricalBalanceVerificationDto verDto = HistoricalBalanceVerificationDto.builder()
                .id(20L)
                .verificationReference("HVER-20")
                .outcome(HistoricalVerificationOutcome.VERIFIED)
                .build();

        FinancialPeriodAuditLogDto auditDto = FinancialPeriodAuditLogDto.builder()
                .id(30L)
                .action("CLOSE_COMPLETED")
                .newStatus(FinancialPeriodStatus.CLOSED)
                .build();

        when(periodService.getLatestSnapshotForPeriod(eq("FPER-2026-11"), any())).thenReturn(snapDto);
        when(periodService.getSnapshotsForPeriod(eq("FPER-2026-11"), any())).thenReturn(List.of(snapDto));
        when(periodService.getSnapshotByReference(eq("LSNAP-10"), any())).thenReturn(snapDto);
        when(periodService.getVerificationsForPeriod(eq("FPER-2026-11"), any())).thenReturn(List.of(verDto));
        when(periodService.getAuditLogsForPeriod(eq("FPER-2026-11"), any())).thenReturn(List.of(auditDto));

        mockMvc.perform(get("/api/v1/referral-financial-periods/FPER-2026-11/snapshots/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.snapshotReference").value("LSNAP-10"));

        mockMvc.perform(get("/api/v1/referral-financial-periods/FPER-2026-11/snapshots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].snapshotReference").value("LSNAP-10"));

        mockMvc.perform(get("/api/v1/referral-financial-periods/snapshots/LSNAP-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.snapshotReference").value("LSNAP-10"));

        mockMvc.perform(get("/api/v1/referral-financial-periods/FPER-2026-11/verifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].verificationReference").value("HVER-20"));

        mockMvc.perform(get("/api/v1/referral-financial-periods/FPER-2026-11/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].action").value("CLOSE_COMPLETED"));
    }
}

