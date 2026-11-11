package com.hyrrapp.modules.referral.consent.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.model.CaptureMethod;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import com.hyrrapp.modules.referral.consent.model.DisclosureStatus;
import com.hyrrapp.modules.referral.consent.service.CandidateConsentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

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
class ReferralCandidateConsentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CandidateConsentService consentService;

    @InjectMocks
    private ReferralCandidateConsentController consentController;

    private ObjectMapper objectMapper;
    private UserPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        candidatePrincipal = UserPrincipal.builder()
                .id(50L)
                .email("cand@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return candidatePrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(consentController)
                .setCustomArgumentResolvers(authPrincipalResolver)
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/referral/consent/capture returns 200 with consent DTO")
    void captureConsent_endpoint() throws Exception {
        CaptureConsentRequest request = CaptureConsentRequest.builder()
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .applicationId(101L)
                .policyVersion("v1")
                .presentedTextSnapshot("Consent terms text")
                .captureMethod(CaptureMethod.WEB_FORM_AFFIRMATIVE)
                .build();

        CandidateConsentDto dto = CandidateConsentDto.builder()
                .id(1L)
                .candidateUserId(50L)
                .jobApplicationId(101L)
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .consentStatus(ConsentStatus.GRANTED)
                .policyVersion("v1")
                .createdAt(LocalDateTime.now())
                .build();

        when(consentService.captureConsent(any(), any(), any(), eq(candidatePrincipal)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/consent/capture")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.consentStatus").value("GRANTED"))
                .andExpect(jsonPath("$.data.consentPurpose").value("RECRUITMENT_APPLICATION"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/consent/{id}/withdraw returns 200 with withdrawn consent")
    void withdrawConsent_endpoint() throws Exception {
        WithdrawConsentRequest request = WithdrawConsentRequest.builder()
                .withdrawalReason("No longer interested")
                .build();

        CandidateConsentDto dto = CandidateConsentDto.builder()
                .id(1L)
                .candidateUserId(50L)
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .consentStatus(ConsentStatus.WITHDRAWN)
                .withdrawalReason("No longer interested")
                .build();

        when(consentService.withdrawConsent(eq(1L), any(), any(), any(), eq(candidatePrincipal)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/consent/1/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consentStatus").value("WITHDRAWN"))
                .andExpect(jsonPath("$.data.withdrawalReason").value("No longer interested"));
    }

    @Test
    @DisplayName("GET /api/v1/referral/consent/{id} returns 200 with consent DTO")
    void getConsent_endpoint() throws Exception {
        CandidateConsentDto dto = CandidateConsentDto.builder()
                .id(1L)
                .candidateUserId(50L)
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .consentStatus(ConsentStatus.GRANTED)
                .build();

        when(consentService.getConsentById(1L, candidatePrincipal)).thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/consent/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @DisplayName("POST /api/v1/referral/consent/disclosure/acknowledge returns 200")
    void acknowledgeDisclosure_endpoint() throws Exception {
        AcknowledgeDisclosureRequest request = AcknowledgeDisclosureRequest.builder()
                .jobApplicationId(101L)
                .referralSubmissionId(5L)
                .build();

        ReferralDisclosureDto dto = ReferralDisclosureDto.builder()
                .id(10L)
                .jobApplicationId(101L)
                .referralSubmissionId(5L)
                .disclosureStatus(DisclosureStatus.ACKNOWLEDGED)
                .build();

        when(consentService.acknowledgeReferralDisclosure(any(), any(), any(), eq(candidatePrincipal)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referral/consent/disclosure/acknowledge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.disclosureStatus").value("ACKNOWLEDGED"));
    }
}

