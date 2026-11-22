package com.hyrrapp.modules.support.customer.feedback;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.customer.feedback.controller.CustomerSupportFeedbackController;
import com.hyrrapp.modules.support.customer.feedback.dto.*;
import com.hyrrapp.modules.support.customer.feedback.service.CustomerSupportFeedbackService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CustomerSupportFeedbackControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private CustomerSupportFeedbackService feedbackService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @InjectMocks
    private CustomerSupportFeedbackController controller;

    @BeforeEach
    void setUp() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated("candidate@hirrapp.com", "n/a", java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        lenient().when(userRepository.findByEmail("candidate@hirrapp.com"))
                .thenReturn(Optional.of(User.builder().id(2L).email("candidate@hirrapp.com").name("Test Candidate").build()));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .defaultRequest(get("/").principal(authentication))
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/support/preferences returns user support preferences")
    void testGetPreferences() throws Exception {
        CustomerSupportPreferencesDto dto = CustomerSupportPreferencesDto.builder()
                .userId(2L)
                .emailNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .feedbackInvitationsEnabled(true)
                .preferredChannel("IN_APP")
                .mandatorySecurityAlertsEnabled(true)
                .build();

        when(feedbackService.getPreferences(anyLong())).thenReturn(dto);

        mockMvc.perform(get("/api/v1/support/preferences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.emailNotificationsEnabled").value(true))
                .andExpect(jsonPath("$.preferredChannel").value("IN_APP"))
                .andExpect(jsonPath("$.mandatorySecurityAlertsEnabled").value(true));
    }

    @Test
    @DisplayName("PUT /api/v1/support/preferences updates user support preferences")
    void testUpdatePreferences() throws Exception {
        UpdateCustomerSupportPreferencesRequest request = UpdateCustomerSupportPreferencesRequest.builder()
                .preferredChannel("EMAIL")
                .emailNotificationsEnabled(true)
                .inAppNotificationsEnabled(false)
                .build();

        CustomerSupportPreferencesDto updated = CustomerSupportPreferencesDto.builder()
                .userId(2L)
                .preferredChannel("EMAIL")
                .emailNotificationsEnabled(true)
                .inAppNotificationsEnabled(false)
                .feedbackInvitationsEnabled(true)
                .mandatorySecurityAlertsEnabled(true)
                .build();

        when(feedbackService.updatePreferences(anyLong(), any())).thenReturn(updated);

        mockMvc.perform(put("/api/v1/support/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredChannel").value("EMAIL"))
                .andExpect(jsonPath("$.inAppNotificationsEnabled").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/feedback/eligibility returns eligibility status")
    void testCheckEligibility() throws Exception {
        SupportFeedbackEligibilityDto eligibility = SupportFeedbackEligibilityDto.builder()
                .publicReference("HIRR-ELG01")
                .ticketStatus("RESOLVED")
                .eligible(true)
                .alreadySubmitted(false)
                .build();

        when(feedbackService.checkFeedbackEligibility(eq("HIRR-ELG01"), anyLong(), any(), anyBoolean()))
                .thenReturn(eligibility);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-ELG01/feedback/eligibility"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference").value("HIRR-ELG01"))
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.alreadySubmitted").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{reference}/feedback submits rating and returns CREATED")
    void testSubmitFeedback() throws Exception {
        SubmitSupportFeedbackRequest request = SubmitSupportFeedbackRequest.builder()
                .rating(5)
                .feedbackCategory("RESOLUTION_QUALITY")
                .comment("Excellent quick resolution!")
                .build();

        SupportFeedbackRecordDto record = SupportFeedbackRecordDto.builder()
                .feedbackId("FB-HIRR-SUB01-101")
                .publicReference("HIRR-SUB01")
                .rating(5)
                .ratingLabel("Very Satisfied")
                .feedbackCategory("RESOLUTION_QUALITY")
                .comment("Excellent quick resolution!")
                .createdAt(Instant.now())
                .build();

        when(feedbackService.submitFeedback(eq("HIRR-SUB01"), any(), anyLong(), any(), any(), anyBoolean(), any()))
                .thenReturn(record);

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-SUB01/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.feedbackId").value("FB-HIRR-SUB01-101"))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.ratingLabel").value("Very Satisfied"));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/feedback returns recorded feedback")
    void testGetFeedback() throws Exception {
        SupportFeedbackRecordDto record = SupportFeedbackRecordDto.builder()
                .feedbackId("FB-HIRR-GET01-102")
                .publicReference("HIRR-GET01")
                .rating(4)
                .ratingLabel("Satisfied")
                .createdAt(Instant.now())
                .build();

        when(feedbackService.getFeedbackForTicket(eq("HIRR-GET01"), anyLong(), any(), anyBoolean()))
                .thenReturn(record);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-GET01/feedback"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedbackId").value("FB-HIRR-GET01-102"))
                .andExpect(jsonPath("$.rating").value(4));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/feedback returns 204 No Content when no feedback")
    void testGetFeedback_NoContent() throws Exception {
        when(feedbackService.getFeedbackForTicket(eq("HIRR-NOFB"), anyLong(), any(), anyBoolean()))
                .thenReturn(null);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-NOFB/feedback"))
                .andExpect(status().isNoContent());
    }
}

