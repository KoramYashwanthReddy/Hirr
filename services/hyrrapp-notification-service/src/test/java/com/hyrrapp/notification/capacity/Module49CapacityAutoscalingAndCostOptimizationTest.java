package com.hyrrapp.notification.capacity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.capacity.model.*;
import com.hyrrapp.notification.capacity.service.AutoscalingPolicyCoordinator;
import com.hyrrapp.notification.capacity.service.CapacityPlanningService;
import com.hyrrapp.notification.capacity.service.DeliveryCostMonitoringService;
import com.hyrrapp.notification.controller.AdminCapacityAndCostController;
import com.hyrrapp.notification.entity.NotificationChannel;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class Module49CapacityAutoscalingAndCostOptimizationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CapacityPlanningService capacityPlanningService;

    @Autowired
    private DeliveryCostMonitoringService costMonitoringService;

    @Autowired
    private AutoscalingPolicyCoordinator autoscalingCoordinator;

    @Autowired
    private AdminCapacityAndCostController adminController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private SecretKey jwtSigningKey;

    private static final String TEST_JWT_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        this.objectMapper = new ObjectMapper();
        this.jwtSigningKey = Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(jwtSigningKey)
                .compact();
    }

    @Test
    @DisplayName("TC-49-01: Capacity model returns active worker throughput and telemetry")
    void testGetCapacityModel() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(get("/api/admin/capacity-cost/capacity-model")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activeWorkers").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.totalTheoreticalCapacityPerSec").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.data.measuredArrivalRatePerSec").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.data.cpuUtilizationPercent").isNumber())
                .andExpect(jsonPath("$.data.memoryUtilizationPercent").isNumber())
                .andExpect(jsonPath("$.data.dbPoolUtilizationPercent").isNumber());

        CapacityModelDto model = capacityPlanningService.calculateCapacityModel();
        assertThat(model.getActiveWorkers()).isGreaterThanOrEqualTo(1);
        assertThat(model.getTotalTheoreticalCapacityPerSec()).isGreaterThan(0.0);
        assertThat(model.getEvaluatedAt()).isNotNull();
    }

    @Test
    @DisplayName("TC-49-02: Queue drain time formula calculates net processing velocity and infinity on overload")
    void testQueueDrainTimeCalculation() {
        // Scenario 1: Nominal backlog with positive net processing rate
        double drainTime = capacityPlanningService.estimateQueueDrainTime(500, 200.0, 50.0);
        // Net rate = 150/sec. 500 / 150 = 3.33 seconds
        assertThat(drainTime).isEqualTo(3.33);

        // Scenario 2: Zero pending items
        double zeroDrain = capacityPlanningService.estimateQueueDrainTime(0, 200.0, 50.0);
        assertThat(zeroDrain).isEqualTo(0.0);

        // Scenario 3: Overload where arrival rate exceeds processing rate
        double infiniteDrain = capacityPlanningService.estimateQueueDrainTime(1000, 100.0, 150.0);
        assertThat(infiniteDrain).isEqualTo(Double.POSITIVE_INFINITY);
    }

    @Test
    @DisplayName("TC-49-03: Delivery cost monitoring evaluates FinOps metrics and per-1k unit costs")
    void testDeliveryCostSummary() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // Record synthetic delivery costs
        costMonitoringService.recordDeliveryCost("SENDGRID", NotificationChannel.EMAIL, 0.05, false);
        costMonitoringService.recordDeliveryCost("AWS_SES", NotificationChannel.EMAIL, 0.02, false);
        costMonitoringService.recordDeliveryCost("INTERNAL", NotificationChannel.IN_APP, 0.001, false);

        mockMvc.perform(get("/api/admin/capacity-cost/cost-report")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currency").value("USD"))
                .andExpect(jsonPath("$.data.totalNotificationOperatingCostUsd").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.data.costByProvider", notNullValue()))
                .andExpect(jsonPath("$.data.costByChannel", notNullValue()));

        DeliveryCostSummaryDto summary = costMonitoringService.calculateDeliveryCostSummary(
                LocalDateTime.now().minusDays(1), LocalDateTime.now());
        assertThat(summary.getCurrency()).isEqualTo("USD");
        assertThat(summary.getTotalNotificationOperatingCostUsd()).isGreaterThan(0.0);
        assertThat(summary.getCostByProvider()).containsKey("SENDGRID");
    }

    @Test
    @DisplayName("TC-49-04: Retry cost overhead tracking and cost anomaly detection")
    void testCostAnomalyDetection() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // Record a series of retries to track retry cost overhead
        for (int i = 0; i < 5; i++) {
            costMonitoringService.recordDeliveryCost("SENDGRID", NotificationChannel.EMAIL, 0.0085, true);
        }

        mockMvc.perform(get("/api/admin/capacity-cost/cost-anomaly")
                        .param("thresholdPer1000", "0.50") // Low threshold to trigger anomaly
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentCostPer1000").isNumber())
                .andExpect(jsonPath("$.data.thresholdCostPer1000").value(0.50));

        CostAnomalyReportDto report = costMonitoringService.detectCostAnomalies(0.50);
        assertThat(report.getEvaluatedAt()).isNotNull();
        assertThat(report.getThresholdCostPer1000()).isEqualTo(0.50);
    }

    @Test
    @DisplayName("TC-49-05: Capacity saturation check evaluates resource pressure and alerts")
    void testCapacitySaturationCheck() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(get("/api/admin/capacity-cost/saturation-check")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saturationSeverity").isString())
                .andExpect(jsonPath("$.data.recommendedAction").isString());

        SaturationCheckResultDto saturation = capacityPlanningService.checkCapacitySaturation();
        assertThat(saturation.getSaturationSeverity()).isIn("NORMAL", "ELEVATED", "WARNING", "CRITICAL");
        assertThat(saturation.getRecommendedAction()).isNotBlank();
    }

    @Test
    @DisplayName("TC-49-06: Autoscaling coordinator enforces downstream PostgreSQL connection safety clamping")
    void testAutoscalingClampingByDatabaseConnectionBudget() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // Verify calculation: with 100 total DB connections, 10 reserve, poolSize 10:
        // safeMaxReplicas = (100 - 10) / 10 = 9 pods
        int safeMax = autoscalingCoordinator.calculateSafeMaxReplicas(100, 10, 10);
        assertThat(safeMax).isEqualTo(9);

        // With 50 total DB connections, 10 reserve, poolSize 10:
        // safeMax = (50 - 10) / 10 = 4 pods
        int smallDbSafeMax = autoscalingCoordinator.calculateSafeMaxReplicas(50, 10, 10);
        assertThat(smallDbSafeMax).isEqualTo(4);

        mockMvc.perform(get("/api/admin/capacity-cost/scaling-policy")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.workloadName").value("hyrrapp-notification-service"))
                .andExpect(jsonPath("$.data.currentReplicas").value(2))
                .andExpect(jsonPath("$.data.maxSafeReplicasCappedByDb").value(9))
                .andExpect(jsonPath("$.data.recommendedAction").isString());

        AutoscalingPolicyDto policy = autoscalingCoordinator.evaluateScalingPolicy();
        assertThat(policy.getWorkloadName()).isEqualTo("hyrrapp-notification-service");
        assertThat(policy.getMaxSafeReplicasCappedByDb()).isLessThanOrEqualTo(10);
    }

    @Test
    @DisplayName("TC-49-07: Synthetic capacity benchmark measures throughput and percentile latencies")
    void testCapacityBenchmarkSimulation() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(post("/api/admin/capacity-cost/benchmark-simulation")
                        .param("concurrency", "4")
                        .param("iterations", "100")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalRequests").value(100))
                .andExpect(jsonPath("$.data.successfulRequests").value(100))
                .andExpect(jsonPath("$.data.throughputRps").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.data.p50LatencyMs").isNumber())
                .andExpect(jsonPath("$.data.p95LatencyMs").isNumber())
                .andExpect(jsonPath("$.data.p99LatencyMs").isNumber())
                .andExpect(jsonPath("$.data.errorRatePercent").value(0.0));

        CapacityBenchmarkResultDto benchmark = capacityPlanningService.runBenchmarkSimulation(4, 50);
        assertThat(benchmark.getSuccessfulRequests()).isEqualTo(50);
        assertThat(benchmark.getThroughputRps()).isGreaterThan(0.0);
        assertThat(benchmark.getP99LatencyMs()).isGreaterThanOrEqualTo(benchmark.getP50LatencyMs());
    }

    @Test
    @DisplayName("TC-49-08: Security RBAC denies unauthenticated and unauthorized non-admin access")
    void testSecurityRbacEnforcement() throws Exception {
        // 1. Unauthenticated -> 401 Unauthorized
        mockMvc.perform(get("/api/admin/capacity-cost/capacity-model")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // 2. Candidate role -> 403 Forbidden
        String candidateToken = generateToken(201L, "candidate@test.com", "CANDIDATE", 1L);
        mockMvc.perform(get("/api/admin/capacity-cost/capacity-model")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // 3. Recruiter role -> 403 Forbidden
        String recruiterToken = generateToken(301L, "recruiter@test.com", "RECRUITER", 1L);
        mockMvc.perform(get("/api/admin/capacity-cost/cost-report")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // 4. SuperAdmin role -> 200 OK
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);
        mockMvc.perform(get("/api/admin/capacity-cost/capacity-model")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}

