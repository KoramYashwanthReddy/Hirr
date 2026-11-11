package com.hyrrapp.modules.referral.superadmin.killswitch.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.*;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlAction;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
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

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 85: Super Admin Referral Emergency Control Controller Tests")
class SuperAdminReferralEmergencyControlControllerTest {

    @Mock
    private ReferralEmergencyControlService emergencyControlService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        SuperAdminReferralEmergencyControlController controller =
                new SuperAdminReferralEmergencyControlController(emergencyControlService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Verify @PreAuthorize requires SUPER_ADMIN or REFERRAL_KILLSWITCH_MANAGE or REFERRAL_EMERGENCY_MANAGE")
    void shouldHaveProperSecurityAnnotation() {
        PreAuthorize preAuth = SuperAdminReferralEmergencyControlController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).contains("hasRole('SUPER_ADMIN')");
        assertThat(preAuth.value()).contains("hasAuthority('REFERRAL_KILLSWITCH_MANAGE')");
        assertThat(preAuth.value()).contains("hasAuthority('REFERRAL_EMERGENCY_MANAGE')");
    }

    @Test
    @DisplayName("GET /status should return emergency controls summary")
    void shouldGetControlsSummary() throws Exception {
        EmergencyControlsSummaryDto summary = EmergencyControlsSummaryDto.builder()
                .globalSuspensionActive(false)
                .totalControlsConfigured(6)
                .totalActiveControls(1)
                .globalControlsActive(1)
                .campaignSpecificControlsActive(0)
                .statusByType(Map.of("GLOBAL_REFERRAL_SUSPENSION", false, "CREDIT_ISSUANCE", true))
                .generatedAt(LocalDateTime.now())
                .build();

        when(emergencyControlService.getControlsSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/superadmin/referrals/kill-switch/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalActiveControls").value(1))
                .andExpect(jsonPath("$.data.globalSuspensionActive").value(false));
    }

    @Test
    @DisplayName("GET /controls should return all emergency controls")
    void shouldGetAllControls() throws Exception {
        EmergencyControlStatusDto control = EmergencyControlStatusDto.builder()
                .id(1L)
                .controlType(ReferralEmergencyControlType.CREDIT_ISSUANCE)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason("Scheduled ledger integrity check")
                .version(1L)
                .build();

        when(emergencyControlService.getAllControls()).thenReturn(List.of(control));

        mockMvc.perform(get("/api/v1/superadmin/referrals/kill-switch/controls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].controlType").value("CREDIT_ISSUANCE"))
                .andExpect(jsonPath("$.data[0].active").value(true));
    }

    @Test
    @DisplayName("GET /controls/{controlId} should return control details")
    void shouldGetControlById() throws Exception {
        EmergencyControlStatusDto control = EmergencyControlStatusDto.builder()
                .id(5L)
                .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                .scope(EmergencyControlScope.GLOBAL)
                .active(false)
                .version(2L)
                .build();

        when(emergencyControlService.getControl(5L)).thenReturn(control);

        mockMvc.perform(get("/api/v1/superadmin/referrals/kill-switch/controls/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.controlType").value("GLOBAL_REFERRAL_SUSPENSION"));
    }

    @Test
    @DisplayName("GET /controls/{controlId} should return 404 when not found")
    void shouldReturn404WhenControlNotFound() throws Exception {
        when(emergencyControlService.getControl(999L))
                .thenThrow(new ReferralNotFoundException("Emergency control not found with id: 999"));

        mockMvc.perform(get("/api/v1/superadmin/referrals/kill-switch/controls/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /impact should return operational impact assessment")
    void shouldPreviewOperationalImpact() throws Exception {
        EmergencyControlImpactDto impact = EmergencyControlImpactDto.builder()
                .controlType(ReferralEmergencyControlType.CREDIT_ISSUANCE)
                .scope(EmergencyControlScope.GLOBAL)
                .impactSeverity("CRITICAL")
                .blockedOperations(List.of("Financial Ledger", "Credit Award"))
                .preservedOperations(List.of("Wallet balance queries"))
                .operationalGuidance("Suspends credit issuance platform-wide.")
                .build();

        when(emergencyControlService.previewImpact(
                eq(ReferralEmergencyControlType.CREDIT_ISSUANCE), eq(EmergencyControlScope.GLOBAL), any()))
                .thenReturn(impact);

        mockMvc.perform(get("/api/v1/superadmin/referrals/kill-switch/impact")
                        .param("controlType", "CREDIT_ISSUANCE")
                        .param("scope", "GLOBAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.impactSeverity").value("CRITICAL"))
                .andExpect(jsonPath("$.data.operationalGuidance").value("Suspends credit issuance platform-wide."));
    }

    @Test
    @DisplayName("POST /activate should activate emergency control")
    void shouldActivateControl() throws Exception {
        ActivateEmergencyControlRequest request = ActivateEmergencyControlRequest.builder()
                .controlType(ReferralEmergencyControlType.REWARD_QUALIFICATION)
                .scope(EmergencyControlScope.GLOBAL)
                .reason("Anomalous interview milestones detected")
                .incidentReference("INC-5511")
                .build();

        EmergencyControlStatusDto responseDto = EmergencyControlStatusDto.builder()
                .id(12L)
                .controlType(ReferralEmergencyControlType.REWARD_QUALIFICATION)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason(request.getReason())
                .incidentReference(request.getIncidentReference())
                .activatedByEmail("superadmin@hyrrapp.com")
                .version(1L)
                .build();

        when(emergencyControlService.activateControl(any(ActivateEmergencyControlRequest.class), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/superadmin/referrals/kill-switch/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(12))
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    @DisplayName("POST /controls/{controlId}/deactivate should deactivate emergency control")
    void shouldDeactivateControl() throws Exception {
        DeactivateEmergencyControlRequest request = DeactivateEmergencyControlRequest.builder()
                .reason("Milestone verification service restored")
                .incidentReference("INC-5511")
                .expectedVersion(1L)
                .build();

        EmergencyControlStatusDto responseDto = EmergencyControlStatusDto.builder()
                .id(12L)
                .controlType(ReferralEmergencyControlType.REWARD_QUALIFICATION)
                .scope(EmergencyControlScope.GLOBAL)
                .active(false)
                .reason(request.getReason())
                .deactivatedByEmail("superadmin@hyrrapp.com")
                .version(2L)
                .build();

        when(emergencyControlService.deactivateControl(eq(12L), any(DeactivateEmergencyControlRequest.class), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/superadmin/referrals/kill-switch/controls/12/deactivate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(12))
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    @DisplayName("GET /history should return paged audit history")
    void shouldGetAuditHistory() throws Exception {
        EmergencyControlAuditDto audit = EmergencyControlAuditDto.builder()
                .id(100L)
                .controlId(12L)
                .controlType(ReferralEmergencyControlType.REWARD_QUALIFICATION)
                .scope(EmergencyControlScope.GLOBAL)
                .action(EmergencyControlAction.ACTIVATED)
                .reason("Anomalous interview milestones detected")
                .operatorEmail("superadmin@hyrrapp.com")
                .createdAt(LocalDateTime.now())
                .build();

        when(emergencyControlService.getControlAuditHistory(any()))
                .thenReturn(new PageImpl<>(List.of(audit), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/superadmin/referrals/kill-switch/history")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].action").value("ACTIVATED"))
                .andExpect(jsonPath("$.data.content[0].operatorEmail").value("superadmin@hyrrapp.com"));
    }
}

