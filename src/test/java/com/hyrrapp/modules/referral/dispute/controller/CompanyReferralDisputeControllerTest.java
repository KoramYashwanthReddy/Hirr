package com.hyrrapp.modules.referral.dispute.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dispute.dto.ReferralDisputeDetailDto;
import com.hyrrapp.modules.referral.dispute.dto.ReferralDisputeSummaryDto;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.service.ReferralDisputeService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 87: Company Referral Dispute Controller Tests")
class CompanyReferralDisputeControllerTest {

    @Mock
    private ReferralDisputeService disputeService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        CompanyReferralDisputeController controller = new CompanyReferralDisputeController(disputeService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("Class security enforces company roles")
    void shouldEnforceCompanyRoles() {
        PreAuthorize classAuth = CompanyReferralDisputeController.class.getAnnotation(PreAuthorize.class);
        assertThat(classAuth).isNotNull();
        assertThat(classAuth.value()).contains("COMPANY_OWNER");
        assertThat(classAuth.value()).contains("COMPANY_ADMIN");
        assertThat(classAuth.value()).contains("RECRUITER");
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/disputes returns 200 with paginated disputes")
    void shouldReturnCompanyDisputes() throws Exception {
        ReferralDisputeSummaryDto summary = ReferralDisputeSummaryDto.builder()
                .id(10L)
                .disputeReference("DSP-202611-00010")
                .referralSubmissionId(501L)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .status(DisputeStatus.UNDER_REVIEW)
                .expectedCredits(new BigDecimal("100.00"))
                .actualCredits(BigDecimal.ZERO)
                .companyId(100L)
                .createdAt(LocalDateTime.now())
                .build();

        PageImpl<ReferralDisputeSummaryDto> page = new PageImpl<>(List.of(summary), PageRequest.of(0, 20), 1);
        when(disputeService.getCompanyDisputes(eq(100L), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/company/100/referrals/disputes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].disputeReference").value("DSP-202611-00010"))
                .andExpect(jsonPath("$.data.content[0].companyId").value(100));
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/disputes/{ref} returns 200 when dispute belongs to company")
    void shouldReturnDisputeDetailWhenBelongsToCompany() throws Exception {
        ReferralDisputeDetailDto detail = ReferralDisputeDetailDto.builder()
                .id(10L)
                .disputeReference("DSP-202611-00010")
                .referralSubmissionId(501L)
                .companyId(100L)
                .status(DisputeStatus.UNDER_REVIEW)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .expectedCredits(new BigDecimal("100.00"))
                .actualCredits(BigDecimal.ZERO)
                .build();

        when(disputeService.getDisputeDetail(eq("DSP-202611-00010"), any())).thenReturn(detail);

        mockMvc.perform(get("/api/v1/company/100/referrals/disputes/DSP-202611-00010"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.disputeReference").value("DSP-202611-00010"))
                .andExpect(jsonPath("$.data.companyId").value(100));
    }

    @Test
    @DisplayName("GET /api/v1/company/{companyId}/referrals/disputes/{ref} returns 403 Forbidden when companyId mismatch")
    void shouldReturnForbiddenWhenCompanyIdMismatch() throws Exception {
        ReferralDisputeDetailDto detail = ReferralDisputeDetailDto.builder()
                .id(10L)
                .disputeReference("DSP-202611-00010")
                .referralSubmissionId(501L)
                .companyId(999L) // belongs to company 999, but request is for company 100
                .status(DisputeStatus.UNDER_REVIEW)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .build();

        when(disputeService.getDisputeDetail(eq("DSP-202611-00010"), any())).thenReturn(detail);

        mockMvc.perform(get("/api/v1/company/100/referrals/disputes/DSP-202611-00010"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Dispute does not belong to specified company"));
    }
}

