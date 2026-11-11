package com.hyrrapp.modules.referral.privacy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.privacy.controller.SuperAdminReferralPrivacyController;
import com.hyrrapp.modules.referral.privacy.dto.*;
import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import com.hyrrapp.modules.referral.privacy.enums.ReferralRetentionAction;
import com.hyrrapp.modules.referral.privacy.service.ReferralPrivacyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 95: Super Admin Referral Privacy Controller Tests")
class SuperAdminReferralPrivacyControllerTest {

    @Mock
    private ReferralPrivacyService privacyService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SuperAdminReferralPrivacyController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private User adminUser;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();

        adminUser = User.builder()
                .id(1L)
                .email("superadmin@hyrrapp.internal")
                .firstName("Super")
                .lastName("Admin")
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/privacy/policies - Lists retention policies")
    void getRetentionPolicies_success() throws Exception {
        ReferralRetentionPolicyDto policy = ReferralRetentionPolicyDto.builder()
                .id(1L)
                .policyCode("RET-REF-CANDIDATE-INACTIVE")
                .categoryName("CANDIDATE_SUBMISSION")
                .retentionDays(180)
                .action(ReferralRetentionAction.ANONYMIZE)
                .enabled(true)
                .build();

        when(privacyService.getRetentionPolicies()).thenReturn(List.of(policy));

        mockMvc.perform(get("/api/v1/superadmin/referrals/privacy/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].policyCode").value("RET-REF-CANDIDATE-INACTIVE"))
                .andExpect(jsonPath("$.data[0].retentionDays").value(180));
    }

    @Test
    @DisplayName("PUT /api/v1/superadmin/referrals/privacy/policies/{id} - Updates retention policy")
    void updateRetentionPolicy_success() throws Exception {
        UpdateReferralRetentionPolicyRequest updateReq = UpdateReferralRetentionPolicyRequest.builder()
                .retentionDays(90)
                .action(ReferralRetentionAction.PURGE)
                .enabled(true)
                .description("Updated 90 days purge")
                .build();

        ReferralRetentionPolicyDto updatedDto = ReferralRetentionPolicyDto.builder()
                .id(1L)
                .policyCode("RET-REF-CANDIDATE-INACTIVE")
                .retentionDays(90)
                .action(ReferralRetentionAction.PURGE)
                .enabled(true)
                .description("Updated 90 days purge")
                .build();

        when(privacyService.updateRetentionPolicy(eq(1L), any(UpdateReferralRetentionPolicyRequest.class)))
                .thenReturn(updatedDto);

        mockMvc.perform(put("/api/v1/superadmin/referrals/privacy/policies/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.retentionDays").value(90))
                .andExpect(jsonPath("$.data.action").value("PURGE"));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/privacy/retention/execute - Triggers retention sweep")
    void executeRetentionSweep_success() throws Exception {
        ExecuteRetentionSweepRequest sweepReq = ExecuteRetentionSweepRequest.builder()
                .dryRun(false)
                .batchSize(50)
                .build();

        RetentionSweepResultDto resultDto = RetentionSweepResultDto.builder()
                .dryRun(false)
                .policiesEvaluated(3)
                .eligibleSubmissionsCount(5)
                .eligibleEvidenceDocumentsCount(2)
                .totalRecordsAnonymized(5)
                .totalFilesPurged(2)
                .totalRecordsHeld(0)
                .statusMessage("Retention policy execution complete")
                .categoryBreakdown(Map.of("CANDIDATE_SUBMISSION", 5, "VERIFICATION_EVIDENCE", 2))
                .build();

        when(privacyService.executeRetentionSweep(eq(false), eq(50), anyString()))
                .thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/superadmin/referrals/privacy/retention/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sweepReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.dryRun").value(false))
                .andExpect(jsonPath("$.data.totalRecordsAnonymized").value(5))
                .andExpect(jsonPath("$.data.totalFilesPurged").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/superadmin/referrals/privacy/requests - Lists all privacy requests with pagination")
    void getAllPrivacyRequests_success() throws Exception {
        ReferralPrivacyRequestDto dto = ReferralPrivacyRequestDto.builder()
                .id(1L)
                .requestRef("REQ-PRV-999")
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .status(ReferralPrivacyRequestStatus.COMPLETED)
                .candidateUserId(101L)
                .build();

        Page<ReferralPrivacyRequestDto> page = new PageImpl<>(List.of(dto));
        when(privacyService.getAllPrivacyRequests(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/privacy/requests")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].requestRef").value("REQ-PRV-999"));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/privacy/legal-holds - Applies legal hold")
    void applyLegalHold_success() throws Exception {
        ApplyLegalHoldRequest holdReq = ApplyLegalHoldRequest.builder()
                .scope(ReferralLegalHoldScope.CANDIDATE)
                .targetId(101L)
                .reason("Regulatory subpoena pending")
                .build();

        ReferralLegalHoldDto holdDto = ReferralLegalHoldDto.builder()
                .id(10L)
                .holdRef("HLD-REF-001")
                .scope(ReferralLegalHoldScope.CANDIDATE)
                .targetId(101L)
                .reason("Regulatory subpoena pending")
                .active(true)
                .placedByEmail("superadmin@hyrrapp.internal")
                .placedAt(LocalDateTime.now())
                .build();

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("superadmin@hyrrapp.internal");
        when(userRepository.findByEmail("superadmin@hyrrapp.internal")).thenReturn(Optional.of(adminUser));
        when(privacyService.applyLegalHold(any(ApplyLegalHoldRequest.class), eq(1L), eq("superadmin@hyrrapp.internal")))
                .thenReturn(holdDto);

        mockMvc.perform(post("/api/v1/superadmin/referrals/privacy/legal-holds")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.holdRef").value("HLD-REF-001"))
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/superadmin/referrals/privacy/legal-holds/{id}/release - Releases legal hold")
    void releaseLegalHold_success() throws Exception {
        ReleaseLegalHoldRequest releaseReq = ReleaseLegalHoldRequest.builder()
                .releaseReason("Subpoena resolved and closed")
                .build();

        ReferralLegalHoldDto holdDto = ReferralLegalHoldDto.builder()
                .id(10L)
                .holdRef("HLD-REF-001")
                .scope(ReferralLegalHoldScope.CANDIDATE)
                .targetId(101L)
                .active(false)
                .releaseReason("Subpoena resolved and closed")
                .releasedAt(LocalDateTime.now())
                .build();

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("superadmin@hyrrapp.internal");
        when(userRepository.findByEmail("superadmin@hyrrapp.internal")).thenReturn(Optional.of(adminUser));
        when(privacyService.releaseLegalHold(eq(10L), any(ReleaseLegalHoldRequest.class), eq(1L)))
                .thenReturn(holdDto);

        mockMvc.perform(post("/api/v1/superadmin/referrals/privacy/legal-holds/10/release")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(releaseReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.releaseReason").value("Subpoena resolved and closed"));
    }
}

