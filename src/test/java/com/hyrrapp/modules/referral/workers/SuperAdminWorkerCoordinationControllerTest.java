package com.hyrrapp.modules.referral.workers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.referral.superadmin.workers.controller.SuperAdminWorkerCoordinationController;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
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
@DisplayName("Module 93: Super Admin Worker Coordination Controller Tests")
class SuperAdminWorkerCoordinationControllerTest {

    @Mock
    private WorkerLeaseCoordinator leaseCoordinator;

    @Mock
    private ReliableCreditLifecycleWorkerService workerService;

    @InjectMocks
    private SuperAdminWorkerCoordinationController controller;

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
    @DisplayName("GET /metrics returns 200 OK with worker telemetry")
    void testGetWorkerMetrics() throws Exception {
        WorkerLeaseMetricsDto metrics = WorkerLeaseMetricsDto.builder()
                .readyCount(15L)
                .claimedCount(3L)
                .succeededCount(800L)
                .retryWaitCount(2L)
                .deadLetterCount(1L)
                .suspendedCount(0L)
                .totalRecoveredLeases(5L)
                .activeInstanceId("instance-test-node-1")
                .build();

        when(leaseCoordinator.getMetrics()).thenReturn(metrics);

        mockMvc.perform(get("/api/v1/superadmin/referrals/workers/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.readyCount").value(15))
                .andExpect(jsonPath("$.data.claimedCount").value(3))
                .andExpect(jsonPath("$.data.succeededCount").value(800))
                .andExpect(jsonPath("$.data.totalRecoveredLeases").value(5))
                .andExpect(jsonPath("$.data.activeInstanceId").value("instance-test-node-1"));
    }

    @Test
    @DisplayName("GET /leases returns 200 OK with paginated lease records")
    void testGetWorkerLeases() throws Exception {
        WorkerTaskLeaseEntity lease = WorkerTaskLeaseEntity.builder()
                .id(1L)
                .taskKey("SWEEP:CREDIT_MATURATION")
                .workerType(WorkerType.CREDIT_MATURATION_SWEEP)
                .status(WorkerTaskStatus.CLAIMED)
                .ownerInstanceId("node-01")
                .fencingToken(2L)
                .attemptCount(1)
                .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        PageImpl<WorkerTaskLeaseEntity> page = new PageImpl<>(List.of(lease), PageRequest.of(0, 20), 1);
        when(leaseCoordinator.getLeases(isNull(), isNull(), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/superadmin/referrals/workers/leases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].taskKey").value("SWEEP:CREDIT_MATURATION"))
                .andExpect(jsonPath("$.data.content[0].workerType").value("CREDIT_MATURATION_SWEEP"))
                .andExpect(jsonPath("$.data.content[0].fencingToken").value(2));
    }

    @Test
    @DisplayName("POST /recover triggers manual recovery and returns recovered count")
    void testTriggerManualRecovery() throws Exception {
        when(leaseCoordinator.recoverExpiredLeases()).thenReturn(4);

        mockMvc.perform(post("/api/v1/superadmin/referrals/workers/recover"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.recoveredCount").value(4));
    }

    @Test
    @DisplayName("POST /sweeps/maturation triggers coordinated maturation sweep")
    void testTriggerManualMaturationSweep() throws Exception {
        WorkerExecutionSummaryDto summary = WorkerExecutionSummaryDto.builder()
                .workerType("CREDIT_MATURATION_SWEEP")
                .taskKey("SWEEP:CREDIT_MATURATION")
                .leaderAcquired(true)
                .processedCount(15)
                .succeededCount(14)
                .failedCount(1)
                .build();

        when(workerService.executeCoordinatedMaturationSweep(any())).thenReturn(summary);

        mockMvc.perform(post("/api/v1/superadmin/referrals/workers/sweeps/maturation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.workerType").value("CREDIT_MATURATION_SWEEP"))
                .andExpect(jsonPath("$.data.leaderAcquired").value(true))
                .andExpect(jsonPath("$.data.processedCount").value(15))
                .andExpect(jsonPath("$.data.succeededCount").value(14));
    }

    @Test
    @DisplayName("POST /sweeps/expiration triggers coordinated expiration sweep")
    void testTriggerManualExpirationSweep() throws Exception {
        WorkerExecutionSummaryDto summary = WorkerExecutionSummaryDto.builder()
                .workerType("CREDIT_EXPIRATION_SWEEP")
                .taskKey("SWEEP:CREDIT_EXPIRATION")
                .leaderAcquired(true)
                .processedCount(8)
                .succeededCount(8)
                .failedCount(0)
                .build();

        when(workerService.executeCoordinatedExpirationSweep(any())).thenReturn(summary);

        mockMvc.perform(post("/api/v1/superadmin/referrals/workers/sweeps/expiration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.workerType").value("CREDIT_EXPIRATION_SWEEP"))
                .andExpect(jsonPath("$.data.leaderAcquired").value(true))
                .andExpect(jsonPath("$.data.succeededCount").value(8));
    }
}

