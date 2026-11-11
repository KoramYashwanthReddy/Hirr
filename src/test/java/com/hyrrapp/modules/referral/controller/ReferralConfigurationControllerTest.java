package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.service.ReferralConfigurationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 08: Referral Configuration Management & Feature Flag Framework Controller Tests")
class ReferralConfigurationControllerTest {

    @Mock
    private ReferralConfigurationService configurationService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        ReferralConfigurationController controller = new ReferralConfigurationController(configurationService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/configuration/definitions returns 200 with canonical catalogue")
    void shouldGetDefinitions() throws Exception {
        ReferralConfigurationDefinitionDto def = ReferralConfigurationDefinitionDto.builder()
                .configKey("referral.subsystem.enabled")
                .displayName("Referral Subsystem Enabled")
                .category("GENERAL_SETTINGS")
                .valueType("BOOLEAN")
                .defaultValue("true")
                .supportedScope("PLATFORM")
                .editable(true)
                .featureFlag(false)
                .build();
        when(configurationService.getConfigurationDefinitions(null, null)).thenReturn(List.of(def));

        mockMvc.perform(get("/api/v1/referrals/configuration/definitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].configKey").value("referral.subsystem.enabled"))
                .andExpect(jsonPath("$.data[0].editable").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/configuration/effective returns 200 with resolved configurations")
    void shouldGetEffectiveConfigurations() throws Exception {
        ReferralEffectiveConfigurationDto effective = ReferralEffectiveConfigurationDto.builder()
                .configKey("referral.limits.max_active_campaigns")
                .displayName("Max Active Campaigns Per Company")
                .category("REFERRAL_LIMITS")
                .valueType("INTEGER")
                .supportedScope("BOTH")
                .effectiveScope("COMPANY")
                .companyId(101L)
                .effectiveValue("40")
                .platformValue("20")
                .companyOverrideValue("40")
                .defaultValue("20")
                .overriddenAtCompany(true)
                .version(2L)
                .build();
        when(configurationService.getEffectiveConfigurations(any(), eq(101L), isNull()))
                .thenReturn(List.of(effective));

        mockMvc.perform(get("/api/v1/referrals/configuration/effective")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].effectiveValue").value("40"))
                .andExpect(jsonPath("$.data[0].effectiveScope").value("COMPANY"));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/configuration/values updates configuration and returns 200")
    void shouldUpdateConfiguration() throws Exception {
        ReferralConfigurationUpdateRequest req = ReferralConfigurationUpdateRequest.builder()
                .configKey("referral.limits.max_active_campaigns")
                .scope("COMPANY")
                .companyId(101L)
                .value("50")
                .expectedVersion(1L)
                .changeReason("Increase limit")
                .build();

        ReferralEffectiveConfigurationDto updated = ReferralEffectiveConfigurationDto.builder()
                .configKey("referral.limits.max_active_campaigns")
                .effectiveValue("50")
                .effectiveScope("COMPANY")
                .companyId(101L)
                .version(2L)
                .build();

        when(configurationService.updateConfiguration(any(), any(ReferralConfigurationUpdateRequest.class)))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/referrals/configuration/values")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.effectiveValue").value("50"))
                .andExpect(jsonPath("$.data.version").value(2));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/configuration/values returns 409 Conflict on stale expectedVersion")
    void shouldReturn409OnVersionConflict() throws Exception {
        ReferralConfigurationUpdateRequest req = ReferralConfigurationUpdateRequest.builder()
                .configKey("referral.limits.max_active_campaigns")
                .scope("COMPANY")
                .companyId(101L)
                .value("50")
                .expectedVersion(1L)
                .changeReason("Stale update")
                .build();

        when(configurationService.updateConfiguration(any(), any(ReferralConfigurationUpdateRequest.class)))
                .thenThrow(new ReferralConflictException(
                        "REF-CFG-CONFLICT",
                        ReferralErrorCode.INVALID_STATUS_TRANSITION,
                        "Optimistic lock conflict"
                ));

        mockMvc.perform(put("/api/v1/referrals/configuration/values")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/configuration/values returns 400 Bad Request on validation failure")
    void shouldReturn400OnValidationFailure() throws Exception {
        ReferralConfigurationUpdateRequest req = ReferralConfigurationUpdateRequest.builder()
                .configKey("referral.limits.max_active_campaigns")
                .scope("COMPANY")
                .companyId(101L)
                .value("999")
                .changeReason("Invalid limit")
                .build();

        when(configurationService.updateConfiguration(any(), any(ReferralConfigurationUpdateRequest.class)))
                .thenThrow(new ReferralValidationException(
                        "Value exceeds maximum allowed bound",
                        Map.of("value", "Must be <= 200")
                ));

        mockMvc.perform(put("/api/v1/referrals/configuration/values")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REFERRAL_VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("DELETE /api/v1/referrals/configuration/overrides/{configKey} returns 403 Forbidden when unauthorized")
    void shouldReturn403WhenResettingOverrideUnauthorized() throws Exception {
        when(configurationService.resetCompanyOverride(any(), eq("referral.limits.max_active_campaigns"), eq(202L), any()))
                .thenThrow(new ReferralAccessDeniedException(
                        "REF-TENANT-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Cross-tenant access denied"
                ));

        mockMvc.perform(delete("/api/v1/referrals/configuration/overrides/referral.limits.max_active_campaigns")
                        .param("companyId", "202"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REFERRAL_TENANT_ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/configuration/feature-flags/{featureKey}/evaluate returns 200 with evaluation payload")
    void shouldEvaluateFeatureFlag() throws Exception {
        ReferralFeatureFlagEvaluationDto eval = ReferralFeatureFlagEvaluationDto.builder()
                .featureKey("referral.feature.company_campaigns")
                .displayName("Feature Flag: Company Referral Campaigns")
                .companyId(101L)
                .enabled(true)
                .globalEnabled(true)
                .companyOverrideEnabled(true)
                .defaultEnabled(true)
                .effectiveScope("COMPANY_OVERRIDE")
                .build();

        when(configurationService.evaluateFeatureFlag(any(), eq("referral.feature.company_campaigns"), eq(101L)))
                .thenReturn(eval);

        mockMvc.perform(get("/api/v1/referrals/configuration/feature-flags/referral.feature.company_campaigns/evaluate")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.effectiveScope").value("COMPANY_OVERRIDE"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/configuration/history returns 200 with paginated Module 07 audit events")
    void shouldGetConfigurationHistory() throws Exception {
        ReferralAuditEventDto eventDto = ReferralAuditEventDto.builder()
                .id(801L)
                .eventType("REFERRAL_POLICY_UPDATED")
                .outcome("SUCCESS")
                .companyId(101L)
                .resourceType("REFERRAL_CONFIGURATION")
                .changeSummary("Updated COMPANY referral configuration 'referral.limits.max_active_campaigns' from '20' to '50'")
                .occurredAt(LocalDateTime.now())
                .build();

        when(configurationService.getConfigurationHistory(any(), eq(101L), isNull(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(eventDto), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referrals/configuration/history")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].eventType").value("REFERRAL_POLICY_UPDATED"))
                .andExpect(jsonPath("$.data.content[0].resourceType").value("REFERRAL_CONFIGURATION"));
    }
}
