package com.hyrrapp.common.slo;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.slo.dto.*;
import com.hyrrapp.common.slo.entity.*;
import com.hyrrapp.common.slo.repository.*;
import com.hyrrapp.common.slo.service.impl.SloReliabilityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module132SloErrorBudgetsTest {

    @Mock
    private SliDefinitionRepository sliRepository;

    @Mock
    private SloDefinitionRepository sloRepository;

    @Mock
    private SloEvaluationRepository evaluationRepository;

    @Mock
    private SloAlertRuleRepository ruleRepository;

    @Mock
    private SloAlertRepository alertRepository;

    @Mock
    private SloAuditLedgerRepository ledgerRepository;

    private SloReliabilityServiceImpl sloService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        sloService = new SloReliabilityServiceImpl(
                sliRepository,
                sloRepository,
                evaluationRepository,
                ruleRepository,
                alertRepository,
                ledgerRepository,
                objectMapper
        );
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 132 metadata, SRE framework, and invariants")
    void test01_getCatalog_returnsModule132MetadataAndInvariants() {
        SloCatalogDto catalog = sloService.getCatalog();
        assertNotNull(catalog);
        assertEquals(28, catalog.getPhase());
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertNotNull(catalog.getModule());
        assertEquals("MODULE-132", catalog.getModule().get("code"));
        assertNotNull(catalog.getGovernance());
        assertEquals("Google SRE Multi-Window Multi-Burn-Rate Model", catalog.getGovernance().get("reliabilityFramework"));
        assertNotNull(catalog.getGovernance().get("invariants"));
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates SLO metrics, approval status, and burn rate states")
    void test02_getSummary_aggregatesSloMetricsAndBurnRates() {
        SliDefinitionEntity sli1 = SliDefinitionEntity.builder().sliId("SLI-01").workflow("AUTH_LOGIN").build();
        SliDefinitionEntity sli2 = SliDefinitionEntity.builder().sliId("SLI-02").workflow("JOB_SEARCH").build();
        when(sliRepository.findAll()).thenReturn(List.of(sli1, sli2));

        SloDefinitionEntity slo1 = SloDefinitionEntity.builder()
                .sloId("SLO-01").approvalStatus("APPROVED").criticality("TIER_1_CORE").status("ACTIVE").build();
        SloDefinitionEntity slo2 = SloDefinitionEntity.builder()
                .sloId("SLO-02").approvalStatus("PROVISIONAL").criticality("TIER_2_CORE").status("ACTIVE").build();
        when(sloRepository.findAll()).thenReturn(List.of(slo1, slo2));
        when(sloRepository.findAllByOrderByCriticalityAscNameAsc()).thenReturn(List.of(slo1, slo2));

        SloEvaluationEntity eval1 = SloEvaluationEntity.builder()
                .sloId("SLO-01").reliabilityState("HEALTHY").evaluatedAt(Instant.now()).build();
        SloEvaluationEntity eval2 = SloEvaluationEntity.builder()
                .sloId("SLO-02").reliabilityState("AT_RISK").evaluatedAt(Instant.now()).build();
        when(evaluationRepository.findAll()).thenReturn(List.of(eval1, eval2));
        when(evaluationRepository.findBySloIdOrderByEvaluatedAtDesc("SLO-01")).thenReturn(List.of(eval1));
        when(evaluationRepository.findBySloIdOrderByEvaluatedAtDesc("SLO-02")).thenReturn(List.of(eval2));

        SloAlertEntity alert1 = SloAlertEntity.builder()
                .alertId("ALT-01").state("FIRING").severity("CRITICAL").build();
        SloAlertEntity alert2 = SloAlertEntity.builder()
                .alertId("ALT-02").state("RESOLVED").severity("HIGH").build();
        when(alertRepository.findAll()).thenReturn(List.of(alert1, alert2));

        SloSummaryDto summary = sloService.getSummary();
        assertNotNull(summary);
        assertEquals(2L, summary.getTotalSlisCount());
        assertEquals(2L, summary.getTotalSlosCount());
        assertEquals(1L, summary.getApprovedSlosCount());
        assertEquals(1L, summary.getProvisionalSlosCount());
        assertEquals(1L, summary.getHealthySlosCount());
        assertEquals(1L, summary.getAtRiskSlosCount());
        assertEquals(1L, summary.getActiveAlertsCount());
        assertEquals(1L, summary.getCriticalAlertsCount());
    }

    @Test
    @DisplayName("Scenario 03: listSlis filters by workflow and measurement type")
    void test03_listSlis_filtersByWorkflowAndType() {
        SliDefinitionEntity sli1 = SliDefinitionEntity.builder()
                .sliId("SLI-01").workflow("AUTH_LOGIN").measurementType("AVAILABILITY").build();
        SliDefinitionEntity sli2 = SliDefinitionEntity.builder()
                .sliId("SLI-02").workflow("AUTH_LOGIN").measurementType("LATENCY").build();
        SliDefinitionEntity sli3 = SliDefinitionEntity.builder()
                .sliId("SLI-03").workflow("JOB_SEARCH").measurementType("AVAILABILITY").build();
        when(sliRepository.findAll()).thenReturn(List.of(sli1, sli2, sli3));

        List<SliDefinitionDto> authAll = sloService.listSlis("AUTH_LOGIN", null);
        assertEquals(2, authAll.size());

        List<SliDefinitionDto> authAvail = sloService.listSlis("AUTH_LOGIN", "AVAILABILITY");
        assertEquals(1, authAvail.size());
        assertEquals("SLI-01", authAvail.get(0).getSliId());
    }

    @Test
    @DisplayName("Scenario 04: getSliById returns SLI or throws IllegalArgumentException")
    void test04_getSliById_returnsSli() {
        SliDefinitionEntity sli = SliDefinitionEntity.builder()
                .sliId("SLI-AUTH-01").name("Auth Success Rate").workflow("AUTH_LOGIN").measurementType("AVAILABILITY").build();
        when(sliRepository.findBySliId("SLI-AUTH-01")).thenReturn(Optional.of(sli));
        when(sliRepository.findBySliId("SLI-UNKNOWN")).thenReturn(Optional.empty());

        SliDefinitionDto found = sloService.getSliById("SLI-AUTH-01");
        assertNotNull(found);
        assertEquals("SLI-AUTH-01", found.getSliId());
        assertEquals("Auth Success Rate", found.getName());

        assertThrows(IllegalArgumentException.class, () -> sloService.getSliById("SLI-UNKNOWN"));
    }

    @Test
    @DisplayName("Scenario 05: createSli persists new SLI and logs to audit ledger")
    void test05_createSli_persistsAndLogs() {
        CreateSliRequest request = CreateSliRequest.builder()
                .name("Resume Download Availability")
                .workflow("RESUME_VAULT")
                .measurementType("AVAILABILITY")
                .numeratorSource("GET /api/v1/resumes/* 2xx")
                .denominatorSource("GET /api/v1/resumes/* total")
                .successCriteria("HTTP status is 200 or 206")
                .targetUnit("PERCENTAGE")
                .aggregationIntervalSeconds(300)
                .ownerTeam("CANDIDATE_PLATFORM")
                .build();

        when(sliRepository.save(any(SliDefinitionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SliDefinitionDto created = sloService.createSli(request, "sre-engineer-1", "ROLE_SUPPORT_AGENT");
        assertNotNull(created);
        assertNotNull(created.getSliId());
        assertTrue(created.getSliId().startsWith("SLI-RESUME-VAULT-"));
        assertEquals("Resume Download Availability", created.getName());
        assertEquals("RESUME_VAULT", created.getWorkflow());

        verify(sliRepository, times(1)).save(any(SliDefinitionEntity.class));
        verify(ledgerRepository, times(1)).save(any(SloAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 06: createSli enforces Auditor Zero-Mutation Guard (INV-SLO-08)")
    void test06_createSli_auditorZeroMutationGuard() {
        CreateSliRequest request = CreateSliRequest.builder()
                .name("Candidate Apply SLI")
                .workflow("CANDIDATE_APPLY")
                .numeratorSource("count_200")
                .denominatorSource("count_all")
                .successCriteria("Status 200 OK")
                .build();

        SecurityException ex1 = assertThrows(SecurityException.class, () ->
                sloService.createSli(request, "auditor-john", "ROLE_SUPPORT_AUDITOR"));
        assertTrue(ex1.getMessage().contains("Auditor Zero-Mutation Guard"));

        SecurityException ex2 = assertThrows(SecurityException.class, () ->
                sloService.createSli(request, "auditor-jane", "ROLE_SUPPORT_QUALITY_AUDITOR"));
        assertTrue(ex2.getMessage().contains("Auditor Zero-Mutation Guard"));

        verify(sliRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 07: listSlos filters by approval status and criticality tier")
    void test07_listSlos_filtersByApprovalAndCriticality() {
        SloDefinitionEntity s1 = SloDefinitionEntity.builder()
                .sloId("SLO-01").approvalStatus("APPROVED").criticality("TIER_1_CORE").status("ACTIVE").build();
        SloDefinitionEntity s2 = SloDefinitionEntity.builder()
                .sloId("SLO-02").approvalStatus("PROVISIONAL").criticality("TIER_1_CORE").status("ACTIVE").build();
        SloDefinitionEntity s3 = SloDefinitionEntity.builder()
                .sloId("SLO-03").approvalStatus("APPROVED").criticality("TIER_2_CORE").status("ACTIVE").build();
        when(sloRepository.findAllByOrderByCriticalityAscNameAsc()).thenReturn(List.of(s1, s2, s3));

        List<SloDefinitionDto> approved = sloService.listSlos("APPROVED", null, null);
        assertEquals(2, approved.size());

        List<SloDefinitionDto> approvedTier1 = sloService.listSlos("APPROVED", "TIER_1_CORE", null);
        assertEquals(1, approvedTier1.size());
        assertEquals("SLO-01", approvedTier1.get(0).getSloId());
    }

    @Test
    @DisplayName("Scenario 08: createSlo initializes PROVISIONAL state and validates target bounds (INV-SLO-02)")
    void test08_createSlo_provisionalStateAndValidation() {
        when(sliRepository.findBySliId(anyString())).thenReturn(Optional.of(SliDefinitionEntity.builder().sliId("SLI-SEARCH-01").build()));
        when(sloRepository.save(any(SloDefinitionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateSloRequest validReq = CreateSloRequest.builder()
                .name("Job Search Latency Target")
                .description("99.5% of search queries under 300ms")
                .sliId("SLI-SEARCH-01")
                .targetPercentage(new BigDecimal("99.50"))
                .latencyThresholdMs(300)
                .measurementWindowDays(30)
                .criticality("TIER_1_CORE")
                .build();

        SloDefinitionDto created = sloService.createSlo(validReq, "sre-engineer-1", "ROLE_SUPPORT_AGENT");
        assertNotNull(created);
        assertEquals("PROVISIONAL", created.getApprovalStatus()); // Invariant INV-SLO-02
        assertEquals(new BigDecimal("99.50"), created.getTargetPercentage());

        // Target <= 0 validation
        CreateSloRequest zeroReq = CreateSloRequest.builder()
                .name("Zero Target")
                .sliId("SLI-01")
                .targetPercentage(BigDecimal.ZERO)
                .build();
        assertThrows(IllegalArgumentException.class, () -> sloService.createSlo(zeroReq, "sre-1", "ROLE_SUPPORT_AGENT"));

        // Target > 100 validation
        CreateSloRequest overReq = CreateSloRequest.builder()
                .name("Over 100 Target")
                .sliId("SLI-01")
                .targetPercentage(new BigDecimal("100.01"))
                .build();
        assertThrows(IllegalArgumentException.class, () -> sloService.createSlo(overReq, "sre-1", "ROLE_SUPPORT_AGENT"));
    }

    @Test
    @DisplayName("Scenario 09: approveSlo transitions PROVISIONAL to APPROVED with audit rationale")
    void test09_approveSlo_updatesToApproved() {
        SloDefinitionEntity existing = SloDefinitionEntity.builder()
                .sloId("SLO-PAY-01")
                .name("Payment Reconciliation SLO")
                .sliId("SLI-PAY-01")
                .targetPercentage(new BigDecimal("99.99"))
                .approvalStatus("PROVISIONAL")
                .build();
        when(sloRepository.findBySloId("SLO-PAY-01")).thenReturn(Optional.of(existing));
        when(sloRepository.save(any(SloDefinitionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApproveSloRequest req = ApproveSloRequest.builder()
                .approvalStatus("APPROVED")
                .rationale("Formal executive sign-off for enterprise financial SLA commitments")
                .build();

        SloDefinitionDto approved = sloService.approveSlo("SLO-PAY-01", req, "vp-engineering", "ROLE_ADMIN");
        assertNotNull(approved);
        assertEquals("APPROVED", approved.getApprovalStatus());
        assertEquals("vp-engineering", approved.getApprover());
        assertNotNull(approved.getApprovedAt());

        verify(ledgerRepository, times(1)).save(any(SloAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 10: approveSlo enforces Auditor Zero-Mutation Guard (INV-SLO-08)")
    void test10_approveSlo_auditorZeroMutationGuard() {
        ApproveSloRequest req = ApproveSloRequest.builder().approvalStatus("APPROVED").build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                sloService.approveSlo("SLO-01", req, "auditor-1", "ROLE_SUPPORT_AUDITOR"));
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));

        verify(sloRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 11: evaluateSlo calculates budget consumed percentage, remaining budget, and burn rate")
    void test11_evaluateSlo_calculatesBudgetConsumptionAndBurnRate() {
        SloDefinitionEntity slo = SloDefinitionEntity.builder()
                .sloId("SLO-EVAL-01")
                .name("Auth Availability")
                .sliId("SLI-AUTH-01")
                .targetPercentage(new BigDecimal("99.00")) // Error budget = 1.00%
                .approvalStatus("APPROVED")
                .build();
        when(sloRepository.findBySloId("SLO-EVAL-01")).thenReturn(Optional.of(slo));
        when(ruleRepository.findBySloId("SLO-EVAL-01")).thenReturn(Collections.emptyList());
        when(evaluationRepository.save(any(SloEvaluationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EvaluateSloRequest request = EvaluateSloRequest.builder()
                .sloId("SLO-EVAL-01")
                .windowMinutes(60)
                .simulatedEligibleEvents(10000L) // Allowed bad events = 10000 * 1% = 100
                .simulatedBadEvents(20L)        // Bad events = 20 -> consumed = 20%
                .build();

        SloEvaluationDto eval = sloService.evaluateSlo(request, "sre-lead", "ROLE_SUPPORT_AGENT");
        assertNotNull(eval);
        assertEquals(new BigDecimal("99.800"), eval.getObservedSliPercentage());
        assertEquals(100L, eval.getAllowedBadEvents());
        assertEquals(new BigDecimal("20.00"), eval.getBudgetConsumedPercentage());
        assertEquals(new BigDecimal("80.00"), eval.getRemainingBudgetPercentage());
        assertEquals(new BigDecimal("0.20"), eval.getBurnRate());
        assertEquals("HEALTHY", eval.getReliabilityState());
        assertNotNull(eval.getEvidenceChecksumSha256());
    }

    @Test
    @DisplayName("Scenario 12: evaluateSlo handles zero traffic and low sample volume safely with INSUFFICIENT_DATA (INV-SLO-03)")
    void test12_evaluateSlo_insufficientDataHandling() {
        SloDefinitionEntity slo = SloDefinitionEntity.builder()
                .sloId("SLO-ZERO-01")
                .name("Low Traffic Outbox")
                .sliId("SLI-OUTBOX-01")
                .targetPercentage(new BigDecimal("99.90"))
                .approvalStatus("APPROVED")
                .build();
        when(sloRepository.findBySloId("SLO-ZERO-01")).thenReturn(Optional.of(slo));
        when(ruleRepository.findBySloId("SLO-ZERO-01")).thenReturn(Collections.emptyList());
        when(evaluationRepository.save(any(SloEvaluationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Zero eligible events
        EvaluateSloRequest zeroReq = EvaluateSloRequest.builder()
                .sloId("SLO-ZERO-01")
                .simulatedEligibleEvents(0L)
                .simulatedBadEvents(0L)
                .build();

        SloEvaluationDto zeroEval = sloService.evaluateSlo(zeroReq, "sre-lead", "ROLE_SUPPORT_AGENT");
        assertEquals("INSUFFICIENT_DATA", zeroEval.getReliabilityState());
        assertEquals(BigDecimal.ZERO, zeroEval.getBudgetConsumedPercentage());
        assertEquals(BigDecimal.valueOf(100.0), zeroEval.getRemainingBudgetPercentage());

        // Low sample volume (< 50 events and 0 bad events)
        EvaluateSloRequest lowReq = EvaluateSloRequest.builder()
                .sloId("SLO-ZERO-01")
                .simulatedEligibleEvents(25L)
                .simulatedBadEvents(0L)
                .build();

        SloEvaluationDto lowEval = sloService.evaluateSlo(lowReq, "sre-lead", "ROLE_SUPPORT_AGENT");
        assertEquals("INSUFFICIENT_DATA", lowEval.getReliabilityState());
    }

    @Test
    @DisplayName("Scenario 13: evaluateSlo fires FIRING operational alert when fast burn rate threshold is exceeded")
    void test13_evaluateSlo_firesAlertOnFastBurnRate() {
        SloDefinitionEntity slo = SloDefinitionEntity.builder()
                .sloId("SLO-FAST-01")
                .name("Job Search Fast Burn")
                .sliId("SLI-SEARCH-01")
                .targetPercentage(new BigDecimal("99.90")) // 0.10% error budget
                .approvalStatus("APPROVED")
                .build();
        when(sloRepository.findBySloId("SLO-FAST-01")).thenReturn(Optional.of(slo));

        SloAlertRuleEntity fastRule = SloAlertRuleEntity.builder()
                .ruleId("RULE-FAST-01")
                .sloId("SLO-FAST-01")
                .name("Job Search Fast Burn 14.4x")
                .alertType("ERROR_BUDGET_FAST_BURN")
                .windowMinutes(60)
                .burnRateThreshold(new BigDecimal("14.40"))
                .severity("CRITICAL")
                .isEnabled(true)
                .runbookUrl("https://wiki.hyrrapp.internal/sre/runbooks/job-search")
                .build();
        when(ruleRepository.findBySloId("SLO-FAST-01")).thenReturn(List.of(fastRule));
        when(evaluationRepository.save(any(SloEvaluationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(alertRepository.findByDedupFingerprintAndState(anyString(), eq("FIRING"))).thenReturn(Optional.empty());

        // Simulate 1000 eligible events, 20 bad events -> error rate = 2.0% -> budget error rate = 0.10% -> burn rate = 20.0x (> 14.4x)
        EvaluateSloRequest req = EvaluateSloRequest.builder()
                .sloId("SLO-FAST-01")
                .windowMinutes(60)
                .simulatedEligibleEvents(1000L)
                .simulatedBadEvents(20L)
                .build();

        SloEvaluationDto eval = sloService.evaluateSlo(req, "sre-operator", "ROLE_SUPPORT_AGENT");
        assertNotNull(eval);
        assertTrue(eval.getBurnRate().compareTo(new BigDecimal("14.40")) >= 0);

        verify(alertRepository, times(1)).save(any(SloAlertEntity.class));
        verify(ledgerRepository, atLeast(2)).save(any(SloAuditLedgerEntity.class)); // 1 for eval, 1 for alert fired
    }

    @Test
    @DisplayName("Scenario 14: evaluateSlo suppresses duplicate alert within cooldown and increments occurrence count (INV-SLO-05)")
    void test14_evaluateSlo_suppressesDuplicateAlertWithinCooldown() {
        SloDefinitionEntity slo = SloDefinitionEntity.builder()
                .sloId("SLO-DEDUP-01")
                .name("Candidate Apply SLO")
                .sliId("SLI-APPLY-01")
                .targetPercentage(new BigDecimal("99.90"))
                .approvalStatus("APPROVED")
                .build();
        when(sloRepository.findBySloId("SLO-DEDUP-01")).thenReturn(Optional.of(slo));

        SloAlertRuleEntity rule = SloAlertRuleEntity.builder()
                .ruleId("RULE-DEDUP-01")
                .sloId("SLO-DEDUP-01")
                .name("Apply Fast Burn Alert")
                .alertType("ERROR_BUDGET_FAST_BURN")
                .burnRateThreshold(new BigDecimal("14.40"))
                .severity("CRITICAL")
                .isEnabled(true)
                .build();
        when(ruleRepository.findBySloId("SLO-DEDUP-01")).thenReturn(List.of(rule));
        when(evaluationRepository.save(any(SloEvaluationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Existing FIRING alert already exists
        SloAlertEntity existingAlert = SloAlertEntity.builder()
                .alertId("ALT-EXISTING-01")
                .ruleId("RULE-DEDUP-01")
                .sloId("SLO-DEDUP-01")
                .state("FIRING")
                .occurrenceCount(1)
                .build();
        when(alertRepository.findByDedupFingerprintAndState(anyString(), eq("FIRING"))).thenReturn(Optional.of(existingAlert));

        EvaluateSloRequest req = EvaluateSloRequest.builder()
                .sloId("SLO-DEDUP-01")
                .simulatedEligibleEvents(1000L)
                .simulatedBadEvents(25L)
                .build();

        sloService.evaluateSlo(req, "sre-operator", "ROLE_SUPPORT_AGENT");

        // Existing alert occurrence count incremented from 1 to 2
        assertEquals(2, existingAlert.getOccurrenceCount());
        verify(alertRepository, times(1)).save(existingAlert);
    }

    @Test
    @DisplayName("Scenario 15: evaluateSlo automatically transitions FIRING alert to RESOLVED on healthy recovery (INV-SLO-06)")
    void test15_evaluateSlo_autoResolvesAlertOnHealthyRecovery() {
        SloDefinitionEntity slo = SloDefinitionEntity.builder()
                .sloId("SLO-RECOV-01")
                .name("Payment Recon SLO")
                .sliId("SLI-PAY-01")
                .targetPercentage(new BigDecimal("99.50"))
                .approvalStatus("APPROVED")
                .build();
        when(sloRepository.findBySloId("SLO-RECOV-01")).thenReturn(Optional.of(slo));

        SloAlertRuleEntity rule = SloAlertRuleEntity.builder()
                .ruleId("RULE-RECOV-01")
                .sloId("SLO-RECOV-01")
                .name("Payment Slow Burn")
                .alertType("ERROR_BUDGET_SLOW_BURN")
                .burnRateThreshold(new BigDecimal("6.00"))
                .severity("HIGH")
                .isEnabled(true)
                .build();
        when(ruleRepository.findBySloId("SLO-RECOV-01")).thenReturn(List.of(rule));
        when(evaluationRepository.save(any(SloEvaluationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Active FIRING alert exists
        SloAlertEntity firingAlert = SloAlertEntity.builder()
                .alertId("ALT-FIRING-01")
                .ruleId("RULE-RECOV-01")
                .sloId("SLO-RECOV-01")
                .state("FIRING")
                .build();
        when(alertRepository.findByDedupFingerprintAndState(anyString(), eq("FIRING"))).thenReturn(Optional.of(firingAlert));

        // Now evaluate with healthy metrics (10,000 eligible, 0 bad -> state is HEALTHY)
        EvaluateSloRequest healthyReq = EvaluateSloRequest.builder()
                .sloId("SLO-RECOV-01")
                .simulatedEligibleEvents(10000L)
                .simulatedBadEvents(0L)
                .build();

        SloEvaluationDto eval = sloService.evaluateSlo(healthyReq, "sre-operator", "ROLE_SUPPORT_AGENT");
        assertEquals("HEALTHY", eval.getReliabilityState());

        // Invariant INV-SLO-06: firing alert is auto-resolved
        assertEquals("RESOLVED", firingAlert.getState());
        assertEquals("system-auto-recovery", firingAlert.getResolvedBy());
        assertNotNull(firingAlert.getResolvedAt());
        verify(alertRepository, times(1)).save(firingAlert);
    }

    @Test
    @DisplayName("Scenario 16: acknowledgeAlert transitions alert state to ACKNOWLEDGED and audits operator")
    void test16_acknowledgeAlert_updatesStateAndLogs() {
        SloAlertEntity alert = SloAlertEntity.builder()
                .alertId("ALT-ACK-01")
                .state("FIRING")
                .severity("CRITICAL")
                .title("Critical Outbox Failure")
                .build();
        when(alertRepository.findByAlertId("ALT-ACK-01")).thenReturn(Optional.of(alert));
        when(alertRepository.save(any(SloAlertEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AcknowledgeAlertRequest req = AcknowledgeAlertRequest.builder()
                .notes("Investigating dead letter outbox processing with primary team")
                .build();

        SloAlertDto acknowledged = sloService.acknowledgeAlert("ALT-ACK-01", req, "sre-oncall-1", "ROLE_SUPPORT_AGENT");
        assertNotNull(acknowledged);
        assertEquals("ACKNOWLEDGED", acknowledged.getState());
        assertEquals("sre-oncall-1", acknowledged.getAcknowledgedBy());
        assertNotNull(acknowledged.getAcknowledgedAt());

        // Auditor guard check on alert acknowledge
        assertThrows(SecurityException.class, () ->
                sloService.acknowledgeAlert("ALT-ACK-01", req, "auditor-1", "ROLE_SUPPORT_AUDITOR"));
    }

    @Test
    @DisplayName("Scenario 17: resolveAlert transitions alert state to RESOLVED with resolution notes")
    void test17_resolveAlert_updatesStateAndLogs() {
        SloAlertEntity alert = SloAlertEntity.builder()
                .alertId("ALT-RES-01")
                .state("ACKNOWLEDGED")
                .severity("HIGH")
                .title("Ticket Lifecycle Latency Alert")
                .build();
        when(alertRepository.findByAlertId("ALT-RES-01")).thenReturn(Optional.of(alert));
        when(alertRepository.save(any(SloAlertEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ResolveAlertRequest req = ResolveAlertRequest.builder()
                .resolutionNotes("Root cause addressed: DB pool exhaustion mitigated via connection pool tuning")
                .build();

        SloAlertDto resolved = sloService.resolveAlert("ALT-RES-01", req, "sre-lead", "ROLE_SUPPORT_AGENT");
        assertNotNull(resolved);
        assertEquals("RESOLVED", resolved.getState());
        assertEquals("sre-lead", resolved.getResolvedBy());
        assertNotNull(resolved.getResolvedAt());

        // Auditor guard check on alert resolve
        assertThrows(SecurityException.class, () ->
                sloService.resolveAlert("ALT-RES-01", req, "auditor-1", "ROLE_SUPPORT_AUDITOR"));
    }

    @Test
    @DisplayName("Scenario 18: getAuditLedger returns cryptographically checksummed event log")
    void test18_getAuditLedger_returnsChainedEvents() {
        SloAuditLedgerEntity e1 = SloAuditLedgerEntity.builder()
                .eventId("LEDGER-01")
                .entityId("SLO-01")
                .action("SLO_CREATED")
                .newState("PROVISIONAL")
                .actor("sre-eng")
                .actorRole("ROLE_SUPPORT_AGENT")
                .sha256Checksum("abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890")
                .createdAt(Instant.now().minusSeconds(120))
                .build();
        SloAuditLedgerEntity e2 = SloAuditLedgerEntity.builder()
                .eventId("LEDGER-02")
                .entityId("SLO-01")
                .action("SLO_APPROVAL_UPDATED")
                .newState("APPROVED")
                .actor("admin")
                .actorRole("ROLE_ADMIN")
                .sha256Checksum("123456abcdef7890123456abcdef7890123456abcdef7890123456abcdef7890")
                .createdAt(Instant.now().minusSeconds(60))
                .build();
        when(ledgerRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(e2, e1));

        List<SloAuditLedgerDto> ledger = sloService.getAuditLedger();
        assertNotNull(ledger);
        assertEquals(2, ledger.size());
        assertEquals("LEDGER-02", ledger.get(0).getEventId());
        assertEquals("APPROVED", ledger.get(0).getNewState());
        assertEquals(64, ledger.get(0).getSha256Checksum().length());
    }
}