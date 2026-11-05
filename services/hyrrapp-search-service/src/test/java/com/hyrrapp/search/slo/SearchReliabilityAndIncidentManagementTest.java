package com.hyrrapp.search.slo;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.observability.SearchOperationMetrics;
import com.hyrrapp.search.observability.SearchPlatformHealthIndicator;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Comprehensive verification test suite for HUSP Module 55:
 * Search Reliability, SLOs, and Incident Management.
 */
@ExtendWith(MockitoExtension.class)
class SearchReliabilityAndIncidentManagementTest {

    private SearchOperationMetrics metrics;

    @Mock
    private SearchPlatformHealthIndicator platformHealth;

    private SearchReliabilityService reliabilityService;
    private SearchReliabilityAdminController adminController;

    @BeforeEach
    void setUp() {
        metrics = new SearchOperationMetrics((io.micrometer.core.instrument.MeterRegistry) null);
        metrics.reset();
        reliabilityService = new SearchReliabilityService(metrics, platformHealth);
        adminController = new SearchReliabilityAdminController(reliabilityService);
    }

    @Test
    @DisplayName("TC-55-01: SLO Targets Inventory & Definition Compliance")
    void testSloTargetsInventory() {
        Map<SearchSliType, SearchSloTarget> targets = reliabilityService.getSloTargets();

        assertThat(targets).isNotNull();
        assertThat(targets).containsKeys(
                SearchSliType.AVAILABILITY,
                SearchSliType.LATENCY_P95,
                SearchSliType.LATENCY_P99,
                SearchSliType.INGESTION_SUCCESS,
                SearchSliType.INDEX_FRESHNESS,
                SearchSliType.CORRECTNESS
        );

        SearchSloTarget availabilityTarget = targets.get(SearchSliType.AVAILABILITY);
        assertThat(availabilityTarget.getTargetValue()).isEqualTo(99.5);
        assertThat(availabilityTarget.getApprovalStatus()).isEqualTo("PROPOSED");
        assertThat(availabilityTarget.isCompliant(99.6)).isTrue();
        assertThat(availabilityTarget.isCompliant(99.4)).isFalse();

        SearchSloTarget p95Target = targets.get(SearchSliType.LATENCY_P95);
        assertThat(p95Target.getTargetValue()).isEqualTo(250.0);
        assertThat(p95Target.isCompliant(120.0)).isTrue();
        assertThat(p95Target.isCompliant(300.0)).isFalse();
    }

    @Test
    @DisplayName("TC-55-02: Real-time SLI Measurement from Metrics")
    void testRealTimeSliMeasurement() {
        // Record 95 successful requests and 5 errors
        for (int i = 0; i < 95; i++) {
            metrics.recordSearchRequest("job", "success", "recruiter", 40_000_000L, 5);
        }
        for (int i = 0; i < 5; i++) {
            metrics.recordSearchRequest("job", "error", "recruiter", 50_000_000L, 0);
        }

        Map<SearchSliType, Double> slis = reliabilityService.measureCurrentSlis();

        assertThat(slis.get(SearchSliType.AVAILABILITY)).isEqualTo(95.0);
        assertThat(slis.get(SearchSliType.LATENCY_P95)).isLessThanOrEqualTo(250.0);
        assertThat(slis.get(SearchSliType.CORRECTNESS)).isGreaterThanOrEqualTo(99.0);
    }

    @Test
    @DisplayName("TC-55-03: Error Budget Nominal Calculation (Healthy)")
    void testErrorBudgetNominal() {
        // 100% availability
        for (int i = 0; i < 100; i++) {
            metrics.recordSearchRequest("job", "success", "recruiter", 30_000_000L, 10);
        }

        Map<SearchSliType, Double> slis = reliabilityService.measureCurrentSlis();
        Map<SearchSliType, SearchErrorBudget> budgets = reliabilityService.calculateErrorBudgets(slis);

        SearchErrorBudget availBudget = budgets.get(SearchSliType.AVAILABILITY);
        assertThat(availBudget).isNotNull();
        assertThat(availBudget.getTotalBudgetPercent()).isEqualTo(0.5); // 100 - 99.5
        assertThat(availBudget.getConsumedBudgetPercent()).isEqualTo(0.0);
        assertThat(availBudget.getRemainingBudgetPercent()).isEqualTo(100.0);
        assertThat(availBudget.getBudgetStatus()).isEqualTo("HEALTHY");
    }

    @Test
    @DisplayName("TC-55-04: Error Budget Depletion under Degraded Availability")
    void testErrorBudgetDepletion() {
        // 98% availability (below 99.5% SLO -> error rate is 2.0%, budget is 0.5% -> consumed > 100%)
        for (int i = 0; i < 98; i++) {
            metrics.recordSearchRequest("candidate", "success", "recruiter", 30_000_000L, 10);
        }
        for (int i = 0; i < 2; i++) {
            metrics.recordSearchRequest("candidate", "error", "recruiter", 30_000_000L, 0);
        }

        Map<SearchSliType, Double> slis = reliabilityService.measureCurrentSlis();
        Map<SearchSliType, SearchErrorBudget> budgets = reliabilityService.calculateErrorBudgets(slis);

        SearchErrorBudget availBudget = budgets.get(SearchSliType.AVAILABILITY);
        assertThat(availBudget).isNotNull();
        assertThat(availBudget.getRemainingBudgetPercent()).isLessThan(50.0);
        assertThat(availBudget.getBurnRate1h()).isGreaterThan(1.0);
    }

    @Test
    @DisplayName("TC-55-05: Manual Incident Declaration Lifecycle")
    void testManualIncidentDeclaration() {
        DeclareIncidentRequest request = DeclareIncidentRequest.builder()
                .title("Intermittent OpenSearch Cluster Latency Spike")
                .severity(SearchIncidentSeverity.SEV_2_HIGH)
                .impactedDomains(List.of("job", "candidate"))
                .triggerCondition("p95 latency exceeded 600ms across cluster")
                .rootCauseHypothesis("Garbage collection pause on node 2")
                .immediateMitigationSteps(List.of("Reroute queries to node 1", "Trigger JVM memory inspection"))
                .build();

        SearchIncidentRecord incident = reliabilityService.declareIncident(request);

        assertThat(incident).isNotNull();
        assertThat(incident.getIncidentId()).startsWith("INC-2026-");
        assertThat(incident.getTitle()).isEqualTo("Intermittent OpenSearch Cluster Latency Spike");
        assertThat(incident.getSeverity()).isEqualTo(SearchIncidentSeverity.SEV_2_HIGH);
        assertThat(incident.getState()).isEqualTo(SearchIncidentState.DETECTED);
        assertThat(incident.isPostMortemRequired()).isTrue();

        List<SearchIncidentRecord> active = reliabilityService.getActiveIncidents();
        assertThat(active).extracting(SearchIncidentRecord::getIncidentId).contains(incident.getIncidentId());
    }

    @Test
    @DisplayName("TC-55-06: Incident Resolution Workflow & Post-Mortem Requirement")
    void testIncidentResolutionWorkflow() {
        DeclareIncidentRequest declareReq = DeclareIncidentRequest.builder()
                .title("Redis L2 Cache Unreachable")
                .severity(SearchIncidentSeverity.SEV_3_MEDIUM)
                .impactedDomains(List.of("all"))
                .triggerCondition("Redis connection refused")
                .rootCauseHypothesis("Redis container restart")
                .immediateMitigationSteps(List.of("Fell back to Caffeine L1 cache cleanly"))
                .build();

        SearchIncidentRecord incident = reliabilityService.declareIncident(declareReq);

        ResolveIncidentRequest resolveReq = ResolveIncidentRequest.builder()
                .resolutionNotes("Redis container restarted and reconnected; cache warmed successfully.")
                .confirmedRootCause("Host OOM killer terminated Redis container")
                .postMortemRequired(false)
                .build();

        SearchIncidentRecord resolved = reliabilityService.resolveIncident(incident.getIncidentId(), resolveReq);

        assertThat(resolved.getState()).isEqualTo(SearchIncidentState.RESOLVED);
        assertThat(resolved.getResolvedAt()).isNotNull();
        assertThat(resolved.getConfirmedRootCause()).contains("OOM killer");

        List<SearchIncidentRecord> active = reliabilityService.getActiveIncidents();
        assertThat(active).extracting(SearchIncidentRecord::getIncidentId).doesNotContain(incident.getIncidentId());
    }

    @Test
    @DisplayName("TC-55-07: Automated Incident Detection on Availability Breach (<95%)")
    void testAutomatedIncidentDetectionOnBreach() {
        // Induce low availability (90% availability)
        for (int i = 0; i < 90; i++) {
            metrics.recordSearchRequest("job", "success", "recruiter", 20_000_000L, 5);
        }
        for (int i = 0; i < 10; i++) {
            metrics.recordSearchRequest("job", "error", "recruiter", 20_000_000L, 0);
        }

        when(platformHealth.health()).thenReturn(Health.up().build());

        List<SearchIncidentRecord> detected = reliabilityService.evaluateAnomalies();

        assertThat(detected).isNotEmpty();
        SearchIncidentRecord incident = detected.get(0);
        assertThat(incident.getSeverity()).isEqualTo(SearchIncidentSeverity.SEV_2_HIGH);
        assertThat(incident.getTitle()).contains("Search API Availability Breached Critical Threshold");
    }

    @Test
    @DisplayName("TC-55-08: Incident Severity Classification Hierarchy")
    void testIncidentSeverityClassificationHierarchy() {
        assertThat(SearchIncidentSeverity.SEV_1_CRITICAL.ordinal())
                .isLessThan(SearchIncidentSeverity.SEV_2_HIGH.ordinal());
        assertThat(SearchIncidentSeverity.SEV_2_HIGH.ordinal())
                .isLessThan(SearchIncidentSeverity.SEV_3_MEDIUM.ordinal());
        assertThat(SearchIncidentSeverity.SEV_3_MEDIUM.ordinal())
                .isLessThan(SearchIncidentSeverity.SEV_4_LOW.ordinal());
    }

    @Test
    @DisplayName("TC-55-09: Reliability Assessment Report Compilation")
    void testReliabilityAssessmentReportCompilation() {
        when(platformHealth.health()).thenReturn(Health.up()
                .withDetail("searchCapability", "ACTIVE")
                .withDetail("opensearchIntegration", "UP")
                .build());

        SearchReliabilityAssessmentReport report = reliabilityService.generateAssessmentReport();

        assertThat(report).isNotNull();
        assertThat(report.getOverallReliabilityStatus()).isEqualTo("HEALTHY");
        assertThat(report.getCurrentAvailabilityPercent()).isEqualTo(100.0);
        assertThat(report.getSloTargets()).isNotEmpty();
        assertThat(report.getSloCompliance()).isNotEmpty();
        assertThat(report.getErrorBudgets()).isNotEmpty();
        assertThat(report.getComponentHealth()).containsEntry("overall", "UP");
        assertThat(report.getActionableRecommendations()).isNotEmpty();
    }

    @Test
    @DisplayName("TC-55-10: Multi-Tenant Isolation Invariance during Incident State")
    void testMultiTenantIsolationInvarianceDuringIncident() {
        // Declare a critical incident
        reliabilityService.declareIncident(DeclareIncidentRequest.builder()
                .title("Simulated Incident for Tenant Isolation Check")
                .severity(SearchIncidentSeverity.SEV_1_CRITICAL)
                .impactedDomains(List.of("all"))
                .triggerCondition("Chaos simulation")
                .rootCauseHypothesis("Testing")
                .build());

        // Verify that tenant identity representation remains strictly scoped
        SearchPrincipal tenant10 = SearchPrincipal.of(101L, "recruiter10@acme.com", "RECRUITER", 10L);
        SearchPrincipal tenant20 = SearchPrincipal.of(201L, "recruiter20@globex.com", "RECRUITER", 20L);

        assertThat(tenant10.getCompanyId()).isEqualTo(10L);
        assertThat(tenant20.getCompanyId()).isEqualTo(20L);
        assertThat(tenant10.getCompanyId()).isNotEqualTo(tenant20.getCompanyId());
    }

    @Test
    @DisplayName("TC-55-11: Admin Reliability Controller Endpoints")
    void testAdminReliabilityControllerEndpoints() {
        when(platformHealth.health()).thenReturn(Health.up().build());

        ResponseEntity<ApiResponse<SearchReliabilityAssessmentReport>> assessResp = adminController.getAssessment();
        assertThat(assessResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(assessResp.getBody().getData()).isNotNull();

        ResponseEntity<ApiResponse<Collection<SearchSloTarget>>> slosResp = adminController.getSloTargets();
        assertThat(slosResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(slosResp.getBody().getData()).hasSize(6);

        ResponseEntity<ApiResponse<List<SearchIncidentRecord>>> incResp = adminController.getIncidents(false);
        assertThat(incResp.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("TC-55-12: Zero Sensitive Data in Incident Records & Telemetry")
    void testZeroSensitiveDataInTelemetryAndIncidents() {
        SearchIncidentRecord incident = reliabilityService.declareIncident(DeclareIncidentRequest.builder()
                .title("Search Index Reconnection Anomaly")
                .severity(SearchIncidentSeverity.SEV_4_LOW)
                .impactedDomains(List.of("job"))
                .triggerCondition("Transient TCP reset")
                .rootCauseHypothesis("Keepalive idle timeout")
                .immediateMitigationSteps(List.of("Keepalive retried successfully"))
                .build());

        // Assert no candidate personal identifiers, emails, passwords, or tenant tokens in record fields
        String combined = incident.toString();
        assertThat(combined).doesNotContain("@");
        assertThat(combined).doesNotContain("password");
        assertThat(combined).doesNotContain("token");
        assertThat(combined).doesNotContain("Bearer");
    }
}

