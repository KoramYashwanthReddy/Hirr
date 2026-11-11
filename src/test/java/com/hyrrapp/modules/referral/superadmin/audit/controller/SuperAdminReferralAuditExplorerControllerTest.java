package com.hyrrapp.modules.referral.superadmin.audit.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.superadmin.audit.dto.*;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ComplianceReportType;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import com.hyrrapp.modules.referral.superadmin.audit.service.ReferralAuditExplorerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 88: Super Admin Referral Audit Explorer Controller Tests")
class SuperAdminReferralAuditExplorerControllerTest {

    @Mock
    private ReferralAuditExplorerService auditExplorerService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralAuditExplorerController controller =
                new SuperAdminReferralAuditExplorerController(auditExplorerService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(
                        new org.springframework.http.converter.ByteArrayHttpMessageConverter(),
                        new MappingJackson2HttpMessageConverter(objectMapper)
                )
                .build();
    }

    @Test
    @DisplayName("Class security enforces SUPER_ADMIN or REFERRAL_AUDIT_EXPLORER authority")
    void shouldEnforceSecurityAnnotations() {
        PreAuthorize classAuth = SuperAdminReferralAuditExplorerController.class.getAnnotation(PreAuthorize.class);
        assertThat(classAuth).isNotNull();
        assertThat(classAuth.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(classAuth.value()).contains("hasAuthority('REFERRAL_AUDIT_EXPLORER')");
    }

    @Test
    @DisplayName("GET /overview returns 200 with overview metrics")
    void shouldReturnAuditOverview() throws Exception {
        AuditExplorerOverviewDto overview = AuditExplorerOverviewDto.builder()
                .totalEventsInScope(500L)
                .totalPrivilegedActions(25L)
                .totalFinancialEvents(180L)
                .totalSecurityDeniedEvents(5L)
                .totalDisputeEvents(12L)
                .categoryCounts(Map.of("FINANCIAL_AND_CREDITS", 180L))
                .outcomeCounts(Map.of("SUCCESS", 495L, "DENIED", 5L))
                .integrityGuarantees(List.of("Append-Only Immutability"))
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(auditExplorerService.getOverview(any(), any(), any(), any())).thenReturn(overview);

        mockMvc.perform(get("/api/v1/superadmin/referrals/audit/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEventsInScope").value(500))
                .andExpect(jsonPath("$.data.totalFinancialEvents").value(180));
    }

    @Test
    @DisplayName("GET /events returns 200 with paginated audit events")
    void shouldSearchAuditEvents() throws Exception {
        ReferralAuditEventDto event = ReferralAuditEventDto.builder()
                .id(1L)
                .eventUuid("rae-test-001")
                .eventType("CREDIT_AWARDED")
                .eventDisplayName("Hirr Credits Awarded")
                .actionCategory("FINANCIAL_AND_CREDITS")
                .actorDisplayName("Super Admin")
                .actorRole("SUPER_ADMIN")
                .outcome("SUCCESS")
                .changeSummary("Awarded 100 Hirr Credits")
                .ledgerTransactionReference("CTX-202611-0001")
                .occurredAt(LocalDateTime.now())
                .build();

        PageImpl<ReferralAuditEventDto> page = new PageImpl<>(List.of(event), PageRequest.of(0, 20), 1);
        when(auditExplorerService.searchEvents(any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/audit/events")
                        .param("category", "FINANCIAL_AND_CREDITS")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].eventUuid").value("rae-test-001"))
                .andExpect(jsonPath("$.data.content[0].ledgerTransactionReference").value("CTX-202611-0001"));
    }

    @Test
    @DisplayName("GET /events/{eventUuid} returns 200 with event detail")
    void shouldReturnEventDetail() throws Exception {
        ReferralAuditEventDto detail = ReferralAuditEventDto.builder()
                .id(1L)
                .eventUuid("rae-test-001")
                .eventType("REFERRAL_STATUS_CHANGED")
                .actionCategory("REFERRAL_LIFECYCLE")
                .changeSummary("Referral updated from SUBMITTED to ACCEPTED")
                .previousStateSnapshot("{\"status\": \"SUBMITTED\"}")
                .resultingStateSnapshot("{\"status\": \"ACCEPTED\"}")
                .occurredAt(LocalDateTime.now())
                .build();

        when(auditExplorerService.getEventDetail(any(), eq("rae-test-001"))).thenReturn(detail);

        mockMvc.perform(get("/api/v1/superadmin/referrals/audit/events/rae-test-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eventUuid").value("rae-test-001"))
                .andExpect(jsonPath("$.data.previousStateSnapshot").value("{\"status\": \"SUBMITTED\"}"));
    }

    @Test
    @DisplayName("GET /timeline/{targetType}/{targetReference} returns 200 with timeline")
    void shouldReturnLifecycleTimeline() throws Exception {
        AuditLifecycleTimelineDto timeline = AuditLifecycleTimelineDto.builder()
                .targetType("REFERRAL")
                .targetReference("501")
                .totalEvents(2)
                .lifecycleStatus("ACCEPTED")
                .coverageNotes("All events chronologically reconstructed.")
                .timelineItems(Collections.emptyList())
                .build();

        when(auditExplorerService.getLifecycleTimeline(any(), eq("REFERRAL"), eq("501"))).thenReturn(timeline);

        mockMvc.perform(get("/api/v1/superadmin/referrals/audit/timeline/REFERRAL/501"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetType").value("REFERRAL"))
                .andExpect(jsonPath("$.data.targetReference").value("501"));
    }

    @Test
    @DisplayName("POST /reports/generate returns 200 with generated report metadata")
    void shouldGenerateComplianceReport() throws Exception {
        ComplianceReportRequestDto request = ComplianceReportRequestDto.builder()
                .reportType(ComplianceReportType.CREDIT_FINANCIAL_AUDIT)
                .exportFormat(ReportExportFormat.CSV)
                .limit(1000)
                .build();

        ComplianceReportSummaryDto summary = ComplianceReportSummaryDto.builder()
                .reportReference("RCR-202611-ABCDEF")
                .reportType(ComplianceReportType.CREDIT_FINANCIAL_AUDIT)
                .reportDisplayName("Hirr Credits Financial & Ledger Audit")
                .exportFormat(ReportExportFormat.CSV)
                .recordCount(42)
                .fileChecksumSha256("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .status("COMPLETED")
                .build();

        when(auditExplorerService.generateComplianceReport(any(), any())).thenReturn(summary);

        mockMvc.perform(post("/api/v1/superadmin/referrals/audit/reports/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reportReference").value("RCR-202611-ABCDEF"))
                .andExpect(jsonPath("$.data.recordCount").value(42));
    }

    @Test
    @DisplayName("GET /reports/{reportReference}/download delivers file with attachment headers")
    void shouldDownloadComplianceReport() throws Exception {
        byte[] csvData = "# HirrApp Compliance Export\r\nEvent UUID,Occurred At\r\nrae-001,2026-11-09\r\n"
                .getBytes(StandardCharsets.UTF_8);

        when(auditExplorerService.exportReportData(any(), eq("RCR-202611-ABCDEF"))).thenReturn(csvData);

        mockMvc.perform(get("/api/v1/superadmin/referrals/audit/reports/RCR-202611-ABCDEF/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"RCR-202611-ABCDEF.csv\""))
                .andExpect(content().contentType("text/csv"));
    }
}

