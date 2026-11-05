package com.hyrrapp.notification.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.controller.AdminRegionalResilienceController;
import com.hyrrapp.notification.recovery.region.*;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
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
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class Module48DisasterRecoveryAndRegionalResilienceTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private RegionalResilienceCoordinator regionalCoordinator;

    @Autowired
    private NotificationRecoveryStateService recoveryStateService;

    @Autowired
    private AdminRegionalResilienceController adminController;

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

        // Ensure state is clean before test execution
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.NORMAL, "TEST_SETUP", "Resetting test state");
        regionalCoordinator.fenceRegion(new FencingCommand("us-east-1", false, "TEST_SETUP", "Reset fencing"));
    }

    @AfterEach
    void tearDown() {
        // Restore region to normal primary state
        regionalCoordinator.fenceRegion(new FencingCommand("us-east-1", false, "TEST_TEARDOWN", "Restore unfenced"));
        recoveryStateService.setRecoveryMode(NotificationRecoveryMode.NORMAL, "TEST_TEARDOWN", "Reset to normal");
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
    @DisplayName("TC-48-01: Query regional resilience status returns valid primary role and warm standby topology")
    void testGetRegionalStatus() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(get("/api/admin/regional-resilience/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.regionId").value("us-east-1"))
                .andExpect(jsonPath("$.data.peerRegionId").value("us-west-2"))
                .andExpect(jsonPath("$.data.regionRole").value("PRIMARY"))
                .andExpect(jsonPath("$.data.deploymentStrategy").value("PRIMARY_WARM_STANDBY"))
                .andExpect(jsonPath("$.data.writerAuthority").value(true))
                .andExpect(jsonPath("$.data.replicationLagMs").isNumber())
                .andExpect(jsonPath("$.data.databaseReachable").value(true))
                .andExpect(jsonPath("$.data.redisReachable").value(true));

        RegionalStatusDto statusDto = regionalCoordinator.getRegionalStatus();
        assertThat(statusDto.getRegionId()).isEqualTo("us-east-1");
        assertThat(statusDto.getPeerRegionId()).isEqualTo("us-west-2");
        assertThat(statusDto.getRegionRole()).isEqualTo(RegionRole.PRIMARY);
        assertThat(statusDto.isWriterAuthority()).isTrue();
        assertThat(statusDto.getDeploymentStrategy()).isEqualTo(RegionalDeploymentStrategy.PRIMARY_WARM_STANDBY);
    }

    @Test
    @DisplayName("TC-48-02: Failover pre-flight check validates replication lag and readiness")
    void testFailoverPreflightCheck() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(get("/api/admin/regional-resilience/preflight")
                        .param("targetRegionId", "us-west-2")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.readyForFailover").value(true))
                .andExpect(jsonPath("$.data.targetRegionId").value("us-west-2"))
                .andExpect(jsonPath("$.data.targetDatabaseWritable").value(true))
                .andExpect(jsonPath("$.data.replicationLagAcceptable").value(true));

        FailoverPreflightCheckDto check = regionalCoordinator.executePreflightCheck("us-west-2");
        assertThat(check.isReadyForFailover()).isTrue();
        assertThat(check.getFailedChecks()).isEmpty();
    }

    @Test
    @DisplayName("TC-48-03: Dry-run failover simulation validates execution plan without modifying state")
    void testDryRunFailoverSimulation() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        RegionalFailoverCommand command = new RegionalFailoverCommand(
                "us-east-1",
                "us-west-2",
                "dr-operator",
                "Testing dry-run failover simulation",
                true, // dryRun
                false
        );

        mockMvc.perform(post("/api/admin/regional-resilience/simulate-dry-run")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.dryRun").value(true))
                .andExpect(jsonPath("$.data.activeWriterRegion").value("us-west-2"))
                .andExpect(jsonPath("$.data.stepLogs", not(empty())));

        // Verify that dry-run did NOT change role or writer authority
        assertThat(regionalCoordinator.hasWriterAuthority()).isTrue();
        assertThat(regionalCoordinator.getRegionalStatus().getRegionRole()).isEqualTo(RegionRole.PRIMARY);
    }

    @Test
    @DisplayName("TC-48-04: Writer fencing revokes writer authority and pauses dispatch")
    void testWriterFencingAndUnfencing() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // 1. Fence the region
        FencingCommand fenceCmd = new FencingCommand(
                "us-east-1",
                true,
                "sre-lead",
                "Isolating primary region to prevent split-brain"
        );

        mockMvc.perform(post("/api/admin/regional-resilience/fence")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fenceCmd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true));

        assertThat(regionalCoordinator.hasWriterAuthority()).isFalse();
        assertThat(regionalCoordinator.getRegionalStatus().getRegionRole()).isEqualTo(RegionRole.FENCED);
        assertThat(recoveryStateService.isDispatchAllowed()).isFalse();
        assertThat(recoveryStateService.getRecoveryMode()).isEqualTo(NotificationRecoveryMode.DISPATCH_PAUSED);

        // 2. Unfence the region
        FencingCommand unfenceCmd = new FencingCommand(
                "us-east-1",
                false,
                "sre-lead",
                "Restoring regional writer authority after network partition resolved"
        );

        mockMvc.perform(post("/api/admin/regional-resilience/fence")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unfenceCmd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true));

        assertThat(regionalCoordinator.hasWriterAuthority()).isTrue();
        assertThat(regionalCoordinator.getRegionalStatus().getRegionRole()).isEqualTo(RegionRole.PRIMARY);
    }

    @Test
    @DisplayName("TC-48-05: Controlled regional failover demotes local primary and sets role to STANDBY")
    void testControlledRegionalFailover() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        RegionalFailoverCommand failoverCmd = new RegionalFailoverCommand(
                "us-east-1",
                "us-west-2",
                "lead-sre",
                "Primary datacenter evacuation exercise",
                false, // real execution
                false
        );

        mockMvc.perform(post("/api/admin/regional-resilience/failover")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failoverCmd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.dryRun").value(false))
                .andExpect(jsonPath("$.data.activeWriterRegion").value("us-west-2"))
                .andExpect(jsonPath("$.data.newRole").value("STANDBY"))
                .andExpect(jsonPath("$.data.stepLogs", hasItem(containsString("Promoting target region"))));

        // After failover from us-east-1 to us-west-2, us-east-1 is demoted to STANDBY
        assertThat(regionalCoordinator.getRegionalStatus().getRegionRole()).isEqualTo(RegionRole.STANDBY);
        assertThat(regionalCoordinator.hasWriterAuthority()).isFalse();
    }

    @Test
    @DisplayName("TC-48-06: Controlled regional failback restores primary writer role to us-east-1")
    void testControlledRegionalFailback() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // First transition to standby as if failed over
        RegionalFailoverCommand failoverCmd = new RegionalFailoverCommand(
                "us-east-1",
                "us-west-2",
                "lead-sre",
                "Pre-failback state initialization",
                false,
                false
        );
        regionalCoordinator.executeFailover(failoverCmd);
        assertThat(regionalCoordinator.hasWriterAuthority()).isFalse();

        // Now initiate failback to us-east-1
        RegionalFailoverCommand failbackCmd = new RegionalFailoverCommand(
                "us-west-2",
                "us-east-1",
                "lead-sre",
                "Failback to restored primary region",
                false,
                false
        );

        mockMvc.perform(post("/api/admin/regional-resilience/failback")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failbackCmd)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.activeWriterRegion").value("us-east-1"))
                .andExpect(jsonPath("$.data.stepLogs", hasItem(containsString("Failback complete"))));

        assertThat(regionalCoordinator.hasWriterAuthority()).isTrue();
        assertThat(regionalCoordinator.getRegionalStatus().getRegionRole()).isEqualTo(RegionRole.PRIMARY);
        assertThat(recoveryStateService.getRecoveryMode()).isEqualTo(NotificationRecoveryMode.NORMAL);
    }

    @Test
    @DisplayName("TC-48-07: Retrieve RTO and RPO assessment metrics")
    void testGetRtoRpoAssessment() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(get("/api/admin/regional-resilience/rto-rpo")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.deploymentStrategy").value("PRIMARY_WARM_STANDBY"))
                .andExpect(jsonPath("$.data.primaryRegion").value("us-east-1"))
                .andExpect(jsonPath("$.data.standbyRegion").value("us-west-2"))
                .andExpect(jsonPath("$.data.components", hasSize(greaterThanOrEqualTo(5))));

        RtoRpoAssessmentDto assessment = regionalCoordinator.getRtoRpoAssessment();
        assertThat(assessment.getDeploymentStrategy()).isEqualTo("PRIMARY_WARM_STANDBY");
        assertThat(assessment.getPrimaryRegion()).isEqualTo("us-east-1");
        assertThat(assessment.getComponents()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("TC-48-08: Security RBAC denies unauthenticated and unauthorized non-admin access")
    void testSecurityRbacEnforcement() throws Exception {
        // 1. Unauthenticated -> 401 Unauthorized
        mockMvc.perform(get("/api/admin/regional-resilience/status")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // 2. Candidate role -> 403 Forbidden
        String candidateToken = generateToken(201L, "candidate@test.com", "CANDIDATE", 1L);
        mockMvc.perform(get("/api/admin/regional-resilience/status")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // 3. Recruiter role -> 403 Forbidden
        String recruiterToken = generateToken(301L, "recruiter@test.com", "RECRUITER", 1L);
        mockMvc.perform(post("/api/admin/regional-resilience/fence")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FencingCommand("us-east-1", true, "recruiter", "illegal"))))
                .andExpect(status().isForbidden());

        // 4. Admin role -> 200 OK
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);
        mockMvc.perform(get("/api/admin/regional-resilience/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
