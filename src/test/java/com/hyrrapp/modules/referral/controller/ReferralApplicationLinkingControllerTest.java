package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.linking.controller.ReferralApplicationLinkingController;
import com.hyrrapp.modules.referral.linking.dto.ApplicationAttributionSummaryDto;
import com.hyrrapp.modules.referral.linking.dto.LinkReferralApplicationRequest;
import com.hyrrapp.modules.referral.linking.dto.LinkageValidationResultDto;
import com.hyrrapp.modules.referral.linking.dto.ReferralApplicationLinkageDto;
import com.hyrrapp.modules.referral.linking.model.LinkageAttributionSource;
import com.hyrrapp.modules.referral.linking.model.LinkageStatus;
import com.hyrrapp.modules.referral.linking.model.LinkageValidationCode;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 30: Referral Application Linking Controller Tests")
class ReferralApplicationLinkingControllerTest {

    @Mock
    private ReferralApplicationLinkingService linkingService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("test@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testPrincipal, null, testPrincipal.getAuthorities())
        );

        ReferralApplicationLinkingController controller = new ReferralApplicationLinkingController(linkingService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referral/application-linking/validate returns 200 with validation result")
    void testValidateLinkage() throws Exception {
        LinkageValidationResultDto result = LinkageValidationResultDto.builder()
                .valid(true)
                .validationCode(LinkageValidationCode.VALID)
                .validationMessage("Criteria satisfied")
                .build();

        when(linkingService.validateLinkage(eq(101L), eq(501L), any()))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/referral/application-linking/validate?referralSubmissionId=101&jobApplicationId=501"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.validationCode").value("VALID"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/application-linking/link creates authoritative link")
    void testLinkReferralToApplication() throws Exception {
        LinkReferralApplicationRequest req = LinkReferralApplicationRequest.builder()
                .referralSubmissionId(101L)
                .jobApplicationId(501L)
                .attributionSource(LinkageAttributionSource.REFERRAL_SUBMISSION)
                .build();

        ReferralApplicationLinkageDto dto = ReferralApplicationLinkageDto.builder()
                .id(888L)
                .linkageReference("LNK-TEST-123456")
                .referralSubmissionId(101L)
                .jobApplicationId(501L)
                .linkageStatus(LinkageStatus.LINKED)
                .isAuthoritative(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(linkingService.linkReferralToApplication(any(LinkReferralApplicationRequest.class), any()))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/application-linking/link")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.linkageReference").value("LNK-TEST-123456"))
                .andExpect(jsonPath("$.data.isAuthoritative").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referral/application-linking/applications/{applicationId} returns attribution summary")
    void testGetApplicationAttribution() throws Exception {
        ApplicationAttributionSummaryDto summary = ApplicationAttributionSummaryDto.builder()
                .applicationId(501L)
                .hasReferral(true)
                .isAuthoritative(true)
                .attributionSource(LinkageAttributionSource.REFERRAL_SUBMISSION)
                .build();

        when(linkingService.getApplicationAttribution(eq(501L), any()))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/referral/application-linking/applications/501"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasReferral").value(true))
                .andExpect(jsonPath("$.data.isAuthoritative").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referral/application-linking/submissions/{submissionId} returns linked applications")
    void testGetReferralApplications() throws Exception {
        ReferralApplicationLinkageDto dto = ReferralApplicationLinkageDto.builder()
                .id(888L)
                .referralSubmissionId(101L)
                .jobApplicationId(501L)
                .build();

        when(linkingService.getReferralApplications(eq(101L), any()))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/referral/application-linking/submissions/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].referralSubmissionId").value(101))
                .andExpect(jsonPath("$.data[0].jobApplicationId").value(501));
    }
}

