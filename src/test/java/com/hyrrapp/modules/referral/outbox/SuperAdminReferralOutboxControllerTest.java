package com.hyrrapp.modules.referral.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxEventItemDto;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventRequest;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventResponse;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import com.hyrrapp.modules.referral.superadmin.outbox.controller.SuperAdminReferralOutboxController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 92: Super Admin Referral Outbox Controller Tests")
class SuperAdminReferralOutboxControllerTest {

    @Mock
    private ReferralOutboxRecoveryService outboxRecoveryService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private SuperAdminReferralOutboxController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("GET /metrics returns 200 OK with outbox metrics payload")
    void testGetOutboxMetrics() throws Exception {
        ReferralOutboxMetricsDto metricsDto = ReferralOutboxMetricsDto.builder()
                .pendingCount(5L)
                .processingCount(1L)
                .deadLetterCount(2L)
                .processedCount(1200L)
                .oldestUnpublishedAgeSeconds(45L)
                .totalPublishedSuccessCount(1200L)
                .totalReplayedCount(4L)
                .build();

        when(outboxRecoveryService.getMetrics()).thenReturn(metricsDto);

        mockMvc.perform(get("/api/v1/superadmin/referrals/outbox/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.pendingCount").value(5))
                .andExpect(jsonPath("$.data.processingCount").value(1))
                .andExpect(jsonPath("$.data.deadLetterCount").value(2))
                .andExpect(jsonPath("$.data.processedCount").value(1200))
                .andExpect(jsonPath("$.data.oldestUnpublishedAgeSeconds").value(45))
                .andExpect(jsonPath("$.data.totalPublishedSuccessCount").value(1200))
                .andExpect(jsonPath("$.data.totalReplayedCount").value(4));
    }

    @Test
    @DisplayName("GET /events returns 200 OK with paginated outbox event items")
    void testGetOutboxEvents() throws Exception {
        ReferralOutboxEventItemDto eventItem = ReferralOutboxEventItemDto.builder()
                .eventId("evt-001")
                .eventType("REFERRAL_CREDIT_AWARD_ISSUED")
                .aggregateType("REFERRAL_CREDIT_AWARD")
                .aggregateId(500L)
                .tenantId("10")
                .status("DEAD_LETTER")
                .attemptCount(5)
                .failureReason("Timeout")
                .createdAt(LocalDateTime.now())
                .build();

        PageImpl<ReferralOutboxEventItemDto> page = new PageImpl<>(List.of(eventItem), PageRequest.of(0, 20), 1);
        when(outboxRecoveryService.getOutboxEvents(eq(OutboxStatus.DEAD_LETTER), isNull(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/outbox/events")
                        .param("status", "DEAD_LETTER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].eventId").value("evt-001"))
                .andExpect(jsonPath("$.data.content[0].eventType").value("REFERRAL_CREDIT_AWARD_ISSUED"))
                .andExpect(jsonPath("$.data.content[0].status").value("DEAD_LETTER"))
                .andExpect(jsonPath("$.data.content[0].attemptCount").value(5));
    }

    @Test
    @DisplayName("POST /events/{eventId}/replay invokes recovery service and returns 200 OK")
    void testReplayEvent() throws Exception {
        String eventId = "evt-poison-999";
        ReplayOutboxEventResponse responseDto = ReplayOutboxEventResponse.builder()
                .eventId(eventId)
                .replayed(true)
                .status("PENDING")
                .message("Outbox event successfully queued for replay")
                .build();

        when(outboxRecoveryService.replayEvent(eq(eventId), eq("Investigated timeout issue"), any()))
                .thenReturn(responseDto);

        ReplayOutboxEventRequest request = new ReplayOutboxEventRequest();
        request.setReason("Investigated timeout issue");

        mockMvc.perform(post("/api/v1/superadmin/referrals/outbox/events/{eventId}/replay", eventId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eventId").value(eventId))
                .andExpect(jsonPath("$.data.replayed").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }
}

