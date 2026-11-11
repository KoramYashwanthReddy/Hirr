package com.hyrrapp.modules.referral.tax.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.tax.dto.*;
import com.hyrrapp.modules.referral.tax.enums.*;
import com.hyrrapp.modules.referral.tax.service.ReferralTaxComplianceService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReferralTaxComplianceControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ReferralTaxComplianceService taxComplianceService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralTaxComplianceController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("POST /policies creates draft policy successfully")
    void testCreatePolicyEndpoint() throws Exception {
        Long companyId = 100L;
        CreateTaxPolicyRequest request = CreateTaxPolicyRequest.builder()
                .policyCode("US-TEST-1")
                .policyName("Test Policy")
                .jurisdiction("US")
                .recipientCategory(RecipientTaxCategory.INDIVIDUAL)
                .rewardCategory(RewardTaxCategory.BOUNTY)
                .effectiveFrom(LocalDateTime.now())
                .calculationMethod(WithholdingCalculationMethod.PERCENTAGE)
                .ratePercentage(new BigDecimal("15.0000"))
                .withholdingBaseType(WithholdingBaseType.GROSS_BOUNTY)
                .currency("USD")
                .build();

        TaxPolicyDto dto = TaxPolicyDto.builder()
                .id(1L)
                .companyId(companyId)
                .policyCode("US-TEST-1")
                .policyName("Test Policy")
                .status(TaxPolicyStatus.DRAFT)
                .build();

        when(taxComplianceService.createDraftPolicy(eq(companyId), any(), any())).thenReturn(dto);

        mockMvc.perform(post("/api/v1/companies/{companyId}/referral-tax/policies", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyCode").value("US-TEST-1"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("GET /policies retrieves paginated list of policies")
    void testGetPoliciesEndpoint() throws Exception {
        Long companyId = 100L;
        TaxPolicyDto dto = TaxPolicyDto.builder()
                .id(1L)
                .companyId(companyId)
                .policyCode("US-TEST-1")
                .policyName("Test Policy")
                .status(TaxPolicyStatus.ACTIVE)
                .build();

        when(taxComplianceService.getPolicies(eq(companyId), any())).thenReturn(new PageImpl<>(List.of(dto)));

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-tax/policies", companyId)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].policyCode").value("US-TEST-1"));
    }

    @Test
    @DisplayName("GET /classifications/clearance/{obligation} checks clearance status")
    void testVerifyClearanceEndpoint() throws Exception {
        Long companyId = 100L;
        String obligation = "OBL-888";

        ComplianceClearanceDto clearance = ComplianceClearanceDto.builder()
                .cleared(true)
                .classificationReference("TAX-CLS-ABC")
                .rewardObligationReference(obligation)
                .classificationStatus(TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING)
                .grossRewardAmount(new BigDecimal("1000.00"))
                .withholdingAmount(new BigDecimal("150.00"))
                .netPayableRewardAmount(new BigDecimal("850.00"))
                .currency("USD")
                .build();

        when(taxComplianceService.verifyComplianceClearance(companyId, obligation)).thenReturn(clearance);

        mockMvc.perform(get("/api/v1/companies/{companyId}/referral-tax/classifications/clearance/{obligation}", companyId, obligation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.cleared").value(true))
                .andExpect(jsonPath("$.data.withholdingAmount").value(150.00))
                .andExpect(jsonPath("$.data.netPayableRewardAmount").value(850.00));
    }
}

