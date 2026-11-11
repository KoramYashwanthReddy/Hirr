package com.hyrrapp.modules.referral.superadmin.audit.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.superadmin.audit.dto.AuditLifecycleTimelineDto;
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
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 88: Company Referral Audit Controller Tests")
class CompanyReferralAuditControllerTest {

    @Mock
    private ReferralAuditExplorerService auditExplorerService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        CompanyReferralAuditController controller = new CompanyReferralAuditController(auditExplorerService);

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
    @DisplayName("Class security enforces company roles")
    void shouldEnforceCompanyRoles() {
        PreAuthorize classAuth = CompanyReferralAuditController.class.getAnnotation(PreAuthorize.class);
        assertThat(classAuth).isNotNull();
        assertThat(classAuth.value()).contains("COMPANY_OWNER");
        assertThat(classAuth.value()).contains("COMPANY_ADMIN");
        assertThat(classAuth.value()).contains("RECRUITER");
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/audit/events returns 200 with company events")
    void shouldReturnCompanyAuditEvents() throws Exception {
        ReferralAuditEventDto event = ReferralAuditEventDto.builder()
                .id(1L)
                .eventUuid("rae-comp-001")
                .companyId(100L)
                .eventType("REFERRAL_SUBMITTED")
                .actionCategory("REFERRAL_LIFECYCLE")
                .outcome("SUCCESS")
                .occurredAt(LocalDateTime.now())
                .build();

        PageImpl<ReferralAuditEventDto> page = new PageImpl<>(List.of(event), PageRequest.of(0, 20), 1);
        when(auditExplorerService.searchEvents(any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/company/100/referrals/audit/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].eventUuid").value("rae-comp-001"))
                .andExpect(jsonPath("$.data.content[0].companyId").value(100));
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/audit/events/{eventUuid} returns 200 when companyId matches")
    void shouldReturnEventDetailWhenMatchesCompany() throws Exception {
        ReferralAuditEventDto event = ReferralAuditEventDto.builder()
                .id(1L)
                .eventUuid("rae-comp-001")
                .companyId(100L)
                .eventType("REFERRAL_SUBMITTED")
                .actionCategory("REFERRAL_LIFECYCLE")
                .occurredAt(LocalDateTime.now())
                .build();

        when(auditExplorerService.getEventDetail(any(), eq("rae-comp-001"))).thenReturn(event);

        mockMvc.perform(get("/api/v1/company/100/referrals/audit/events/rae-comp-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eventUuid").value("rae-comp-001"))
                .andExpect(jsonPath("$.data.companyId").value(100));
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/audit/events/{eventUuid} returns 403 Forbidden on tenant mismatch")
    void shouldReturnForbiddenOnCompanyMismatch() throws Exception {
        ReferralAuditEventDto event = ReferralAuditEventDto.builder()
                .id(1L)
                .eventUuid("rae-comp-001")
                .companyId(999L) // belongs to 999, caller asked for 100
                .eventType("REFERRAL_SUBMITTED")
                .build();

        when(auditExplorerService.getEventDetail(any(), eq("rae-comp-001"))).thenReturn(event);

        mockMvc.perform(get("/api/v1/company/100/referrals/audit/events/rae-comp-001"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Audit event does not belong to specified company"));
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/audit/timeline/{type}/{ref} returns 403 on timeline tenant mismatch")
    void shouldReturnForbiddenOnTimelineCompanyMismatch() throws Exception {
        AuditLifecycleTimelineDto timeline = AuditLifecycleTimelineDto.builder()
                .targetType("REFERRAL")
                .targetReference("501")
                .companyId(999L) // belongs to company 999, caller requested under company 100
                .totalEvents(2)
                .build();

        when(auditExplorerService.getLifecycleTimeline(any(), eq("REFERRAL"), eq("501"))).thenReturn(timeline);

        mockMvc.perform(get("/api/v1/company/100/referrals/audit/timeline/REFERRAL/501"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Timeline does not belong to specified company"));
    }
}

