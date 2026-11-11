package com.hyrrapp.modules.referral.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.event.controller.RecruitmentEventAdminController;
import com.hyrrapp.modules.referral.event.dto.*;
import com.hyrrapp.modules.referral.event.model.EventFailureClassification;
import com.hyrrapp.modules.referral.event.service.RecruitmentEventProcessingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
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
@DisplayName("Module 32: Recruitment Event Admin Controller Tests")
class RecruitmentEventAdminControllerTest {

    private MockMvc mockMvc;

    @Mock
    private RecruitmentEventProcessingService eventProcessingService;

    @InjectMocks
    private RecruitmentEventAdminController adminController;

    private ObjectMapper objectMapper;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .build();

        HandlerMethodArgumentResolver userPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().equals(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return adminPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(adminController)
                .setCustomArgumentResolvers(userPrincipalResolver, new org.springframework.data.web.PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/admin/recruitment-events/metrics returns aggregated metrics")
    void testGetMetrics() throws Exception {
        RecruitmentEventMetricsDto metrics = RecruitmentEventMetricsDto.builder()
                .pendingOutboxCount(12L)
                .dispatchedOutboxCount(450L)
                .failedOutboxCount(3L)
                .deadLetterCount(1L)
                .unresolvedFailuresCount(1L)
                .averageProcessingLatencyMs(110.5)
                .collectedAt(LocalDateTime.now())
                .build();

        when(eventProcessingService.getMetrics(any())).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/admin/recruitment-events/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.pendingOutboxCount").value(12))
                .andExpect(jsonPath("$.data.dispatchedOutboxCount").value(450))
                .andExpect(jsonPath("$.data.deadLetterCount").value(1))
                .andExpect(jsonPath("$.data.unresolvedFailuresCount").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/admin/recruitment-events/failures returns paginated failure records")
    void testGetFailures() throws Exception {
        RecruitmentEventFailureDto failureDto = RecruitmentEventFailureDto.builder()
                .id(101L)
                .eventId("evt-f-101")
                .eventType("APPLICATION_SUBMITTED")
                .failureClassification(EventFailureClassification.TRANSIENT)
                .errorMessage("DB deadlock")
                .attemptCount(3)
                .resolved(false)
                .createdAt(LocalDateTime.now())
                .build();

        Page<RecruitmentEventFailureDto> page = new PageImpl<>(List.of(failureDto), org.springframework.data.domain.PageRequest.of(0, 20), 1);
        when(eventProcessingService.getFailures(eq(false), any(Pageable.class), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/admin/recruitment-events/failures")
                        .param("resolved", "false")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(101))
                .andExpect(jsonPath("$.data.content[0].eventId").value("evt-f-101"))
                .andExpect(jsonPath("$.data.content[0].failureClassification").value("TRANSIENT"))
                .andExpect(jsonPath("$.data.content[0].resolved").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/admin/recruitment-events/failures/{id} returns single failure diagnostic")
    void testGetFailureById() throws Exception {
        RecruitmentEventFailureDto failureDto = RecruitmentEventFailureDto.builder()
                .id(101L)
                .eventId("evt-f-101")
                .eventType("APPLICATION_STATUS_CHANGED")
                .failureClassification(EventFailureClassification.PERMANENT)
                .errorMessage("Schema payload malformed")
                .stackTrace("java.lang.IllegalArgumentException...")
                .attemptCount(1)
                .resolved(false)
                .build();

        when(eventProcessingService.getFailureById(eq(101L), any())).thenReturn(failureDto);

        mockMvc.perform(get("/api/v1/admin/recruitment-events/failures/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(101))
                .andExpect(jsonPath("$.data.eventType").value("APPLICATION_STATUS_CHANGED"))
                .andExpect(jsonPath("$.data.errorMessage").value("Schema payload malformed"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/recruitment-events/failures/{id}/retry triggers retry")
    void testRetryFailure() throws Exception {
        RetryEventResponseDto responseDto = RetryEventResponseDto.builder()
                .failureId(101L)
                .eventId("evt-f-101")
                .status("RESOLVED")
                .message("Event retried and processed successfully")
                .attemptCount(4)
                .retriedAt(LocalDateTime.now())
                .build();

        when(eventProcessingService.retryFailure(eq(101L), any(), any())).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/admin/recruitment-events/failures/101/retry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RetryEventRequest("Admin retry note", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.failureId").value(101))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/recruitment-events/dispatch-pending drains outbox events")
    void testDispatchPending() throws Exception {
        ManualDispatchResponseDto responseDto = ManualDispatchResponseDto.builder()
                .scannedCount(20)
                .dispatchedCount(19)
                .failedCount(1)
                .executionTimeMs(120)
                .status("COMPLETED")
                .build();

        when(eventProcessingService.dispatchPendingEvents(eq(50), any())).thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/admin/recruitment-events/dispatch-pending")
                        .param("batchSize", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.scannedCount").value(20))
                .andExpect(jsonPath("$.data.dispatchedCount").value(19))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }
}
