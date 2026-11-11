package com.hyrrapp.modules.referral.dispute.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dispute.dto.CreateReferralDisputeRequest;
import com.hyrrapp.modules.referral.dispute.dto.ProvideDisputeInformationRequest;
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
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 87: Candidate / Referrer Dispute Controller Tests")
class ReferralDisputeCandidateControllerTest {

    @Mock
    private ReferralDisputeService disputeService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        ReferralDisputeCandidateController controller = new ReferralDisputeCandidateController(disputeService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referrals/disputes submits new dispute")
    void shouldSubmitDispute() throws Exception {
        CreateReferralDisputeRequest request = CreateReferralDisputeRequest.builder()
                .referralSubmissionId(501L)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .disputeReason("Eligible referral completed but reward was not received")
                .build();

        ReferralDisputeDetailDto detail = ReferralDisputeDetailDto.builder()
                .id(1L)
                .disputeReference("DSP-USER-01")
                .status(DisputeStatus.SUBMITTED)
                .build();

        when(disputeService.submitDispute(any(), any())).thenReturn(detail);

        mockMvc.perform(post("/api/v1/referrals/disputes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.disputeReference").value("DSP-USER-01"))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/disputes/my returns user's submitted disputes")
    void shouldReturnMyDisputes() throws Exception {
        ReferralDisputeSummaryDto summary = ReferralDisputeSummaryDto.builder()
                .disputeReference("DSP-MY-01")
                .status(DisputeStatus.UNDER_REVIEW)
                .build();

        when(disputeService.getMyDisputes(any(), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/disputes/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].disputeReference").value("DSP-MY-01"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/disputes/{ref}/messages responds to inquiries")
    void shouldProvideInformation() throws Exception {
        ProvideDisputeInformationRequest req = new ProvideDisputeInformationRequest("Candidate confirmed joining on Oct 1st");
        ReferralDisputeDetailDto detail = ReferralDisputeDetailDto.builder()
                .disputeReference("DSP-MY-01")
                .status(DisputeStatus.UNDER_REVIEW)
                .build();

        when(disputeService.provideInformation(eq("DSP-MY-01"), any(), any())).thenReturn(detail);

        mockMvc.perform(post("/api/v1/referrals/disputes/DSP-MY-01/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}

