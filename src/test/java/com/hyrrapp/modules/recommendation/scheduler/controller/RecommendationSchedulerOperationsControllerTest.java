package com.hyrrapp.modules.recommendation.scheduler.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.dto.RecommendationSchedulerMetricsDto;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.service.RecommendationBackgroundTaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationSchedulerOperationsControllerTest {

    @Mock
    private RecommendationBackgroundTaskService taskService;

    @InjectMocks
    private RecommendationSchedulerOperationsController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal currentPrincipal;

    @BeforeEach
    void setUp() {
        currentPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().equals(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return currentPrincipal;
                    }
                })
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/tasks/metrics returns 200 with operational metrics")
    void testGetSchedulerMetrics() throws Exception {
        RecommendationSchedulerMetricsDto metrics = RecommendationSchedulerMetricsDto.builder()
                .schedulerEnabled(true)
                .totalQueued(3)
                .totalRunning(1)
                .totalCompleted(50)
                .totalFailed(2)
                .workerPoolCoreSize(4)
                .workerPoolMaxSize(8)
                .workerPoolQueueCapacity(100)
                .timestamp(LocalDateTime.now())
                .build();

        when(taskService.getMetrics()).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/recommendations/tasks/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalQueued").value(3))
                .andExpect(jsonPath("$.data.totalCompleted").value(50))
                .andExpect(jsonPath("$.data.schedulerEnabled").value(true));

        verify(taskService).getMetrics();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/tasks/{taskId} returns 200 with task details for admin")
    void testGetTaskDetails_Admin_Success() throws Exception {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .taskId("rec-task-123")
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.QUEUED)
                .priority(3)
                .userId(42L)
                .attempts(0)
                .maxAttempts(3)
                .createdAt(LocalDateTime.now())
                .build();

        when(taskService.getTask("rec-task-123")).thenReturn(task);

        mockMvc.perform(get("/api/v1/recommendations/tasks/rec-task-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.taskId").value("rec-task-123"))
                .andExpect(jsonPath("$.data.status").value("QUEUED"))
                .andExpect(jsonPath("$.data.userId").value(42));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tasks/enqueue enqueues background task and returns 202")
    void testEnqueueTask_Success() throws Exception {
        EnqueueRecommendationTaskRequest req = EnqueueRecommendationTaskRequest.builder()
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .userId(1L)
                .priority(3)
                .build();

        RecommendationBackgroundTask savedTask = RecommendationBackgroundTask.builder()
                .taskId("enqueued-task-999")
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.QUEUED)
                .priority(3)
                .userId(1L)
                .attempts(0)
                .maxAttempts(3)
                .createdAt(LocalDateTime.now())
                .build();

        when(taskService.enqueueTask(any(EnqueueRecommendationTaskRequest.class))).thenReturn(savedTask);

        mockMvc.perform(post("/api/v1/recommendations/tasks/enqueue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.taskId").value("enqueued-task-999"))
                .andExpect(jsonPath("$.data.status").value("QUEUED"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tasks/{taskId}/cancel cancels task and returns 200")
    void testCancelTask_Success() throws Exception {
        RecommendationBackgroundTask existing = RecommendationBackgroundTask.builder()
                .taskId("cancel-task-1")
                .status(RecommendationTaskStatus.QUEUED)
                .userId(1L)
                .build();

        RecommendationBackgroundTask cancelled = RecommendationBackgroundTask.builder()
                .taskId("cancel-task-1")
                .status(RecommendationTaskStatus.CANCELLED)
                .failureMessage("Cancelled by operator")
                .userId(1L)
                .build();

        when(taskService.getTask("cancel-task-1")).thenReturn(existing);
        when(taskService.cancelTask(eq("cancel-task-1"), anyString())).thenReturn(cancelled);

        mockMvc.perform(post("/api/v1/recommendations/tasks/cancel-task-1/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Operator test abort"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/tasks/{taskId}/retry resets failed task and returns 200")
    void testRetryTask_Success() throws Exception {
        RecommendationBackgroundTask retried = RecommendationBackgroundTask.builder()
                .taskId("failed-task-1")
                .status(RecommendationTaskStatus.QUEUED)
                .attempts(0)
                .build();

        when(taskService.retryTask("failed-task-1")).thenReturn(retried);

        mockMvc.perform(post("/api/v1/recommendations/tasks/failed-task-1/retry"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("QUEUED"))
                .andExpect(jsonPath("$.data.attempts").value(0));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/tasks/failed returns 200 with recent failed tasks")
    void testGetRecentFailedTasks_Success() throws Exception {
        RecommendationBackgroundTask failedTask = RecommendationBackgroundTask.builder()
                .taskId("failed-1")
                .status(RecommendationTaskStatus.FAILED)
                .attempts(3)
                .failureMessage("Socket timeout connecting to cache")
                .build();

        when(taskService.getRecentFailedTasks(10)).thenReturn(List.of(failedTask));

        mockMvc.perform(get("/api/v1/recommendations/tasks/failed?limit=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].taskId").value("failed-1"))
                .andExpect(jsonPath("$.data[0].status").value("FAILED"));
    }
}
