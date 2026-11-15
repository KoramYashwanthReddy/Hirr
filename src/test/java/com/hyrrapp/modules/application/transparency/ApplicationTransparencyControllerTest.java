package com.hyrrapp.modules.application.transparency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.transparency.controller.ApplicationTransparencyController;
import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
import com.hyrrapp.modules.application.transparency.enums.CandidateTimelineEventType;
import com.hyrrapp.modules.application.transparency.service.ApplicationTransparencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ApplicationTransparencyControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private ApplicationTransparencyService transparencyService;

    @InjectMocks
    private ApplicationTransparencyController transparencyController;

    private LocalDateTime testTime;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(transparencyController)
                .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver())
                .build();

        testTime = LocalDateTime.now().minusDays(2);
    }

    @Test
    @DisplayName("GET /api/v1/applications/{applicationId}/timeline returns 200 with timeline events")
    void getApplicationTimeline_returns200() throws Exception {
        CandidateTimelineEventDto evt1 = CandidateTimelineEventDto.builder()
                .eventId("APP_SUBMITTED_501")
                .applicationId(501L)
                .timestamp(testTime)
                .eventType(CandidateTimelineEventType.APPLICATION_SUBMITTED)
                .title("Application Submitted")
                .description("Application successfully submitted and entered recruitment queue.")
                .badgeType("primary")
                .actorRole("CANDIDATE")
                .newStatus("APPLIED")
                .isCurrentState(false)
                .build();

        CandidateTimelineEventDto evt2 = CandidateTimelineEventDto.builder()
                .eventId("STATUS_2")
                .applicationId(501L)
                .timestamp(testTime.plusHours(12))
                .eventType(CandidateTimelineEventType.SCREENING_STARTED)
                .title("Qualification Screening Commenced")
                .description("Application moved to active candidate screening.")
                .badgeType("info")
                .actorRole("RECRUITER")
                .previousStatus("APPLIED")
                .newStatus("SCREENING")
                .isCurrentState(true)
                .build();

        when(transparencyService.getCandidateTimeline(eq(501L), any(), isNull(), isNull()))
                .thenReturn(Arrays.asList(evt1, evt2));

        mockMvc.perform(get("/api/v1/applications/501/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].eventId").value("APP_SUBMITTED_501"))
                .andExpect(jsonPath("$.data[0].eventType").value("APPLICATION_SUBMITTED"))
                .andExpect(jsonPath("$.data[0].actorRole").value("CANDIDATE"))
                .andExpect(jsonPath("$.data[1].eventId").value("STATUS_2"))
                .andExpect(jsonPath("$.data[1].eventType").value("SCREENING_STARTED"))
                .andExpect(jsonPath("$.data[1].isCurrentState").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/applications/{applicationId}/timeline with pagination parameters returns 200")
    void getApplicationTimeline_withPagination_returns200() throws Exception {
        CandidateTimelineEventDto evt = CandidateTimelineEventDto.builder()
                .eventId("APP_SUBMITTED_501")
                .applicationId(501L)
                .timestamp(testTime)
                .eventType(CandidateTimelineEventType.APPLICATION_SUBMITTED)
                .title("Application Submitted")
                .build();

        when(transparencyService.getCandidateTimeline(eq(501L), any(), eq(0), eq(10)))
                .thenReturn(Collections.singletonList(evt));

        mockMvc.perform(get("/api/v1/applications/501/timeline?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventId").value("APP_SUBMITTED_501"));
    }

    @Test
    @DisplayName("GET /api/v1/applications/{applicationId}/transparency returns 200 with summary and timeline")
    void getApplicationTransparency_returns200() throws Exception {
        ApplicationTransparencySummaryDto summary = ApplicationTransparencySummaryDto.builder()
                .applicationId(501L)
                .jobId(42L)
                .jobTitle("Principal Engineer")
                .companyName("Enterprise Cloud Corp")
                .canonicalStatus(ApplicationStatus.APPLIED)
                .statusTitle("Application Submitted & Received")
                .timeline(Collections.emptyList())
                .build();

        when(transparencyService.getApplicationTransparency(eq(501L), any())).thenReturn(summary);

        mockMvc.perform(get("/api/v1/applications/501/transparency"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicationId").value(501))
                .andExpect(jsonPath("$.data.canonicalStatus").value("APPLIED"))
                .andExpect(jsonPath("$.data.statusTitle").value("Application Submitted & Received"));
    }
}

