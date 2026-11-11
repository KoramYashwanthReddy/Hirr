package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 07: Referral Audit Logging & Administrative Action History Controller Tests")
class ReferralAuditControllerTest {

    @Mock
    private ReferralAuditService auditService;

    @InjectMocks
    private ReferralAuditController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/audit-history/overview returns 200 OK with audit telemetry")
    void shouldReturnAuditOverview() throws Exception {
        ReferralAuditOverviewDto overview = ReferralAuditOverviewDto.builder()
                .moduleId("MOD-07")
                .moduleName("Referral Audit Logging & Administrative Action History")
                .status("ENFORCED")
                .totalEventTypes(16)
                .totalCategories(4)
                .totalRecordedEventsInScope(42L)
                .appendOnlyImmutabilityEnforced(true)
                .databaseTriggerImmutabilityActive(true)
                .sensitiveFieldRedactionActive(true)
                .transactionalIntegrityGuaranteed(true)
                .categoryCounts(Map.of("REFERRAL_LIFECYCLE", 30L))
                .outcomeCounts(Map.of("SUCCESS", 40L, "DENIED", 2L))
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(auditService.getAuditOverview(any(), eq(101L))).thenReturn(overview);

        mockMvc.perform(get("/api/v1/referrals/audit-history/overview")
                        .param("companyId", "101")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.moduleId").value("MOD-07"))
                .andExpect(jsonPath("$.data.status").value("ENFORCED"))
                .andExpect(jsonPath("$.data.totalEventTypes").value(16))
                .andExpect(jsonPath("$.data.appendOnlyImmutabilityEnforced").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/audit-history/catalogue returns 200 OK with event catalogue")
    void shouldReturnEventCatalogue() throws Exception {
        ReferralAuditEventTypeDto dto = ReferralAuditEventTypeDto.builder()
                .eventType("REFERRAL_SUBMITTED")
                .category("REFERRAL_LIFECYCLE")
                .defaultResourceType("REFERRAL_SUBMISSION")
                .displayName("Referral Submitted to Pipeline")
                .capturesStateChange(true)
                .requiresAdminReason(false)
                .build();

        when(auditService.getEventCatalogue(any())).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/referrals/audit-history/catalogue")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].eventType").value("REFERRAL_SUBMITTED"))
                .andExpect(jsonPath("$.data[0].category").value("REFERRAL_LIFECYCLE"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/{referralId}/audit-history returns 200 OK with chronological referral history")
    void shouldReturnReferralChronologicalHistory() throws Exception {
        ReferralAuditEventDto eventDto = ReferralAuditEventDto.builder()
                .id(7001L)
                .eventUuid("rae-7001")
                .eventType("REFERRAL_STATUS_CHANGED")
                .actionCategory("REFERRAL_LIFECYCLE")
                .referralId(501L)
                .companyId(101L)
                .actorDisplayName("Sam Recruiter")
                .actorRole("RECRUITER")
                .outcome("SUCCESS")
                .changeSummary("Referral status transitioned from SUBMITTED to UNDER_REVIEW")
                .previousStateSnapshot("{\"submissionStatus\":\"SUBMITTED\"}")
                .resultingStateSnapshot("{\"submissionStatus\":\"UNDER_REVIEW\"}")
                .build();

        Page<ReferralAuditEventDto> page = new PageImpl<>(List.of(eventDto), PageRequest.of(0, 20), 1);
        when(auditService.getReferralAuditHistory(any(), eq(501L), eq(101L), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/referrals/501/audit-history")
                        .param("companyId", "101")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(7001))
                .andExpect(jsonPath("$.data.content[0].eventType").value("REFERRAL_STATUS_CHANGED"))
                .andExpect(jsonPath("$.data.content[0].referralId").value(501));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/{referralId}/audit-history/{auditId} returns 200 OK with single event detail")
    void shouldReturnSingleReferralAuditEvent() throws Exception {
        ReferralAuditEventDto eventDto = ReferralAuditEventDto.builder()
                .id(7002L)
                .eventUuid("rae-7002")
                .eventType("REFERRAL_ADMIN_CORRECTED")
                .actionCategory("ADMINISTRATIVE_ACTION")
                .referralId(501L)
                .companyId(101L)
                .adminReason("Verified candidate eligibility")
                .build();

        when(auditService.getReferralAuditEventById(any(), eq(501L), eq(7002L), eq(101L)))
                .thenReturn(eventDto);

        mockMvc.perform(get("/api/v1/referrals/501/audit-history/7002")
                        .param("companyId", "101")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(7002))
                .andExpect(jsonPath("$.data.eventType").value("REFERRAL_ADMIN_CORRECTED"))
                .andExpect(jsonPath("$.data.adminReason").value("Verified candidate eligibility"));
    }

    @Test
    @DisplayName("GET /api/v1/admin/referral/audit-history returns 200 OK with filtered admin audit history")
    void shouldSearchAdminAuditHistory() throws Exception {
        ReferralAuditEventDto eventDto = ReferralAuditEventDto.builder()
                .id(7003L)
                .eventUuid("rae-7003")
                .eventType("REFERRAL_SUBMITTED")
                .actionCategory("REFERRAL_LIFECYCLE")
                .referralId(501L)
                .companyId(101L)
                .outcome("SUCCESS")
                .build();

        when(auditService.searchAdminAuditHistory(any(), any(ReferralAuditSearchRequest.class)))
                .thenReturn(new PageImpl<>(List.of(eventDto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/admin/referral/audit-history")
                        .param("companyId", "101")
                        .param("category", "REFERRAL_LIFECYCLE")
                        .param("page", "0")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(7003))
                .andExpect(jsonPath("$.data.content[0].companyId").value(101));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/{referralId}/audit-actions returns 201 Created when action is recorded")
    void shouldExecuteAuditedAction() throws Exception {
        ReferralAdminActionRequest req = ReferralAdminActionRequest.builder()
                .companyId(101L)
                .actionType("ADMIN_CORRECTION")
                .targetStatus("UNDER_REVIEW")
                .adminReason("Verified candidate was eligible")
                .build();

        ReferralAuditEventDto recorded = ReferralAuditEventDto.builder()
                .id(7004L)
                .eventUuid("rae-7004")
                .eventType("REFERRAL_ADMIN_CORRECTED")
                .actionCategory("ADMINISTRATIVE_ACTION")
                .referralId(501L)
                .companyId(101L)
                .adminReason("Verified candidate was eligible")
                .outcome("SUCCESS")
                .build();

        when(auditService.executeReferralActionWithAudit(any(), eq(501L), any(ReferralAdminActionRequest.class)))
                .thenReturn(recorded);

        mockMvc.perform(post("/api/v1/referrals/501/audit-actions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(7004))
                .andExpect(jsonPath("$.data.eventType").value("REFERRAL_ADMIN_CORRECTED"));
    }

    @Test
    @DisplayName("PUT and DELETE /api/v1/referrals/audit-history/{auditId} return 403 Forbidden (Append-Only Immutability)")
    void shouldRejectAuditRecordUpdateAndDelete() throws Exception {
        doThrow(new ReferralAccessDeniedException(
                "REF-AUDIT-IMMUTABLE",
                ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                "Referral audit records are append-only and immutable."
        )).when(auditService).rejectAuditMutationAttempt(any(), eq(7001L), any());

        mockMvc.perform(put("/api/v1/referrals/audit-history/7001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeSummary\":\"Tampered summary\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("REFERRAL_TENANT_ACCESS_DENIED"));

        mockMvc.perform(delete("/api/v1/referrals/audit-history/7001"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("REFERRAL_TENANT_ACCESS_DENIED"));
    }
}
