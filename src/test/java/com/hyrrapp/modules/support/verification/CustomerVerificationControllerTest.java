package com.hyrrapp.modules.support.verification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.verification.controller.CustomerVerificationController;
import com.hyrrapp.modules.support.verification.dto.*;
import com.hyrrapp.modules.support.verification.service.CustomerVerificationService;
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

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CustomerVerificationControllerTest {

    @Mock
    private CustomerVerificationService verificationService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomerVerificationController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/verification/summary returns 200 OK with summary KPIs")
    void testGetSummary() throws Exception {
        CustomerVerificationSummaryDto summary = CustomerVerificationSummaryDto.builder()
                .totalPolicies(5)
                .activePolicies(5)
                .criticalPoliciesCount(3)
                .highPoliciesCount(2)
                .totalChallenges(3)
                .pendingChallenges(1)
                .verifiedChallenges(1)
                .consumedChallenges(1)
                .abuseBlocksCount(0)
                .securityGuarantees(List.of("Zero Plaintext Storage", "Single-Use Atomic Consumption"))
                .build();

        when(verificationService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/verification/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPolicies").value(5))
                .andExpect(jsonPath("$.activePolicies").value(5))
                .andExpect(jsonPath("$.criticalPoliciesCount").value(3))
                .andExpect(jsonPath("$.securityGuarantees[0]").value("Zero Plaintext Storage"));
    }

    @Test
    @DisplayName("GET /api/v1/support/verification/policies returns 200 OK with policy list")
    void testGetPolicies() throws Exception {
        VerificationPolicyDto policy = VerificationPolicyDto.builder()
                .policyId("POL-SEC-EMAIL-CHANGE")
                .operationId("account.email.change")
                .operationName("Account Email Modification")
                .riskLevel("CRITICAL")
                .requiredAssuranceLevel("STEP_UP_OTP")
                .singleUseRequired(true)
                .status("ACTIVE")
                .build();

        when(verificationService.getPolicies()).thenReturn(List.of(policy));

        mockMvc.perform(get("/api/v1/support/verification/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].policyId").value("POL-SEC-EMAIL-CHANGE"))
                .andExpect(jsonPath("$[0].riskLevel").value("CRITICAL"));
    }

    @Test
    @DisplayName("POST /api/v1/support/verification/challenges/initiate returns 201 Created with challenge details")
    void testInitiateChallenge() throws Exception {
        InitiateVerificationRequest request = InitiateVerificationRequest.builder()
                .operationId("account.email.change")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        InitiateVerificationResponse response = InitiateVerificationResponse.builder()
                .challengeId("CHL-201")
                .operationId("account.email.change")
                .maskedTargetDestination("c***4@example.com")
                .verificationMethod("EMAIL_OTP")
                .challengeTtlSeconds(300)
                .maxAttempts(3)
                .message("Verification challenge initiated")
                .build();

        when(verificationService.initiateChallenge(any(), any(), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/support/verification/challenges/initiate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.challengeId").value("CHL-201"))
                .andExpect(jsonPath("$.maskedTargetDestination").value("c***4@example.com"));
    }

    @Test
    @DisplayName("POST /api/v1/support/verification/challenges/verify returns 200 OK with verification result")
    void testVerifyChallenge() throws Exception {
        SubmitVerificationRequest request = SubmitVerificationRequest.builder()
                .challengeId("CHL-BOOT-103")
                .verificationCode("741852")
                .build();

        SubmitVerificationResponse response = SubmitVerificationResponse.builder()
                .verified(true)
                .challengeId("CHL-BOOT-103")
                .status("VERIFIED")
                .remainingAttempts(2)
                .verificationToken("token-abc-123")
                .message("Identity challenge successfully verified")
                .build();

        when(verificationService.verifyChallenge(any(), any(), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/support/verification/challenges/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.verificationToken").value("token-abc-123"));
    }

    @Test
    @DisplayName("POST /api/v1/support/verification/operations/execute returns 200 OK when authorized")
    void testExecuteSensitiveOperation() throws Exception {
        SensitiveOperationExecutionRequest request = SensitiveOperationExecutionRequest.builder()
                .verificationChallengeId("CHL-BOOT-101")
                .operationId("account.email.change")
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        SensitiveOperationExecutionResult result = SensitiveOperationExecutionResult.builder()
                .success(true)
                .operationId("account.email.change")
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .executionStatus("EXECUTED")
                .outcomeMessage("Email modification authorized and executed successfully")
                .challengeId("CHL-BOOT-101")
                .auditId("AUD-VRF-099")
                .executedAt(Instant.now())
                .build();

        when(verificationService.executeSensitiveOperation(any(), any(), any(), any())).thenReturn(result);

        mockMvc.perform(post("/api/v1/support/verification/operations/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.executionStatus").value("EXECUTED"))
                .andExpect(jsonPath("$.auditId").value("AUD-VRF-099"));
    }
}

