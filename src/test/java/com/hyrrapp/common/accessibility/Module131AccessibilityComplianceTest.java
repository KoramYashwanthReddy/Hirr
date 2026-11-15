package com.hyrrapp.common.accessibility;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.accessibility.dto.*;
import com.hyrrapp.common.accessibility.entity.*;
import com.hyrrapp.common.accessibility.repository.*;
import com.hyrrapp.common.accessibility.service.impl.AccessibilityComplianceServiceImpl;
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
class Module131AccessibilityComplianceTest {

    @Mock
    private AccessibilityAuditRuleRepository ruleRepository;

    @Mock
    private AccessibilityEvaluationRepository evaluationRepository;

    @Mock
    private AccessibilityIssueRepository issueRepository;

    @Mock
    private AccessibilityRemediationRepository remediationRepository;

    @Mock
    private AccessibilityUserPreferenceRepository preferenceRepository;

    @Mock
    private AccessibilityAuditLedgerRepository ledgerRepository;

    private AccessibilityComplianceServiceImpl accessibilityService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        accessibilityService = new AccessibilityComplianceServiceImpl(
                ruleRepository,
                evaluationRepository,
                issueRepository,
                remediationRepository,
                preferenceRepository,
                ledgerRepository,
                objectMapper
        );
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 131 metadata, WCAG 2.2 AA standard, and 8 invariants")
    void test01_getCatalog_returnsModule131MetadataAndInvariants() {
        AccessibilityCatalogDto catalog = accessibilityService.getCatalog();
        assertNotNull(catalog);
        assertEquals(27, catalog.getPhase());
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertNotNull(catalog.getModule());
        assertEquals("MODULE-131", catalog.getModule().get("code"));
        assertNotNull(catalog.getGovernance());
        assertEquals("WCAG 2.2 Level AA", catalog.getGovernance().get("accessibilityStandard"));
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates compliance score, active rules, open issues, and principle breakdown")
    void test02_getSummary_aggregatesAccessibilityMetrics() {
        AccessibilityAuditRuleEntity r1 = AccessibilityAuditRuleEntity.builder()
                .ruleId("R1").wcagCriterion("1.1.1").wcagPrinciple("PERCEIVABLE").severity("CRITICAL").isActive(true).build();
        AccessibilityAuditRuleEntity r2 = AccessibilityAuditRuleEntity.builder()
                .ruleId("R2").wcagCriterion("2.1.1").wcagPrinciple("OPERABLE").severity("MAJOR").isActive(true).build();
        when(ruleRepository.findAll()).thenReturn(List.of(r1, r2));

        AccessibilityIssueEntity i1 = AccessibilityIssueEntity.builder()
                .issueId("I1").ruleId("R1").status("OPEN").severity("CRITICAL").build();
        AccessibilityIssueEntity i2 = AccessibilityIssueEntity.builder()
                .issueId("I2").ruleId("R2").status("RESOLVED").severity("MAJOR").build();
        when(issueRepository.findAll()).thenReturn(List.of(i1, i2));

        AccessibilityEvaluationEntity e1 = AccessibilityEvaluationEntity.builder()
                .evaluationId("E1").complianceScorePercent(new BigDecimal("95.00")).build();
        when(evaluationRepository.findAll()).thenReturn(List.of(e1));

        AccessibilitySummaryDto summary = accessibilityService.getSummary();
        assertNotNull(summary);
        assertEquals(2, summary.getTotalRulesCount());
        assertEquals(2, summary.getActiveRulesCount());
        assertEquals(1, summary.getOpenIssuesCount());
        assertEquals(1, summary.getResolvedIssuesCount());
        assertEquals(1, summary.getCriticalIssuesCount());
        assertEquals(1, summary.getTotalEvaluationsCount());
        assertEquals(new BigDecimal("95.00"), summary.getOverallComplianceScore());
        assertEquals("WCAG 2.2 Level AA", summary.getWcagStandardLevel());
    }

    @Test
    @DisplayName("Scenario 03: getAllRules returns all active WCAG 2.2 rules")
    void test03_getAllRules_returnsAllRules() {
        AccessibilityAuditRuleEntity r1 = AccessibilityAuditRuleEntity.builder()
                .ruleId("RULE-1.4.3").wcagCriterion("1.4.3").title("Contrast").wcagLevel("AA").isActive(true).build();
        when(ruleRepository.findAll()).thenReturn(List.of(r1));

        List<AccessibilityAuditRuleDto> rules = accessibilityService.getAllRules();
        assertEquals(1, rules.size());
        assertEquals("RULE-1.4.3", rules.get(0).getRuleId());
        assertEquals("1.4.3", rules.get(0).getWcagCriterion());
    }

    @Test
    @DisplayName("Scenario 04: getRuleById returns specific rule by ID")
    void test04_getRuleById_returnsRule() {
        AccessibilityAuditRuleEntity r1 = AccessibilityAuditRuleEntity.builder()
                .ruleId("RULE-2.1.1").wcagCriterion("2.1.1").title("Keyboard").wcagLevel("A").isActive(true).build();
        when(ruleRepository.findByRuleId("RULE-2.1.1")).thenReturn(Optional.of(r1));

        AccessibilityAuditRuleDto rule = accessibilityService.getRuleById("RULE-2.1.1");
        assertNotNull(rule);
        assertEquals("RULE-2.1.1", rule.getRuleId());
        assertEquals("Keyboard", rule.getTitle());
    }

    @Test
    @DisplayName("Scenario 05: getRuleById throws IllegalArgumentException when not found")
    void test05_getRuleById_throwsNotFound() {
        when(ruleRepository.findByRuleId("UNKNOWN")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> accessibilityService.getRuleById("UNKNOWN"));
    }

    @Test
    @DisplayName("Scenario 06: runAccessibilityScan evaluates active rules and produces SHA-256 evidence digest")
    void test06_runAccessibilityScan_evaluatesActiveRules() {
        AccessibilityAuditRuleEntity r1 = AccessibilityAuditRuleEntity.builder().ruleId("R1").isActive(true).build();
        when(ruleRepository.findByIsActiveTrue()).thenReturn(List.of(r1));
        when(evaluationRepository.save(any(AccessibilityEvaluationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RunAccessibilityScanRequest req = RunAccessibilityScanRequest.builder()
                .scopeUrl("/frontend/app/user/jobs/jobs.html")
                .pageName("Candidate Job Search")
                .evaluationType("AUTOMATED_SCAN")
                .build();

        AccessibilityEvaluationDto eval = accessibilityService.runAccessibilityScan(req, "admin@hyrrapp.io", "ROLE_ADMIN");
        assertNotNull(eval);
        assertNotNull(eval.getEvaluationId());
        assertEquals(1, eval.getTotalRulesEvaluated());
        assertEquals(1, eval.getPassedRulesCount());
        assertEquals(0, eval.getFailedRulesCount());
        assertEquals(new BigDecimal("100.00"), eval.getComplianceScorePercent());
        assertNotNull(eval.getEvidenceChecksumSha256());
        assertEquals(64, eval.getEvidenceChecksumSha256().length()); // SHA-256 hex length

        verify(evaluationRepository, times(1)).save(any(AccessibilityEvaluationEntity.class));
        verify(ledgerRepository, times(1)).save(any(AccessibilityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 07: runAccessibilityScan enforces Auditor Zero-Mutation Guard rejecting ROLE_SUPPORT_AUDITOR")
    void test07_runAccessibilityScan_auditorZeroMutationGuard_throwsException() {
        RunAccessibilityScanRequest req = RunAccessibilityScanRequest.builder()
                .scopeUrl("/frontend/app/user/jobs/jobs.html")
                .pageName("Candidate Job Search")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                accessibilityService.runAccessibilityScan(req, "auditor@hyrrapp.io", "ROLE_SUPPORT_AUDITOR"));
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
        verify(evaluationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 08: getAllEvaluations returns evaluations ordered by date desc")
    void test08_getAllEvaluations_returnsOrderedByDate() {
        AccessibilityEvaluationEntity e1 = AccessibilityEvaluationEntity.builder()
                .evaluationId("EVAL-1").pageName("Portal").evaluatedAt(Instant.now()).build();
        when(evaluationRepository.findAllByOrderByEvaluatedAtDesc()).thenReturn(List.of(e1));

        List<AccessibilityEvaluationDto> list = accessibilityService.getAllEvaluations();
        assertEquals(1, list.size());
        assertEquals("EVAL-1", list.get(0).getEvaluationId());
    }

    @Test
    @DisplayName("Scenario 09: getEvaluationById returns specific evaluation")
    void test09_getEvaluationById_returnsEvaluation() {
        AccessibilityEvaluationEntity e1 = AccessibilityEvaluationEntity.builder()
                .evaluationId("EVAL-100").pageName("Console").complianceScorePercent(new BigDecimal("100.00")).build();
        when(evaluationRepository.findByEvaluationId("EVAL-100")).thenReturn(Optional.of(e1));

        AccessibilityEvaluationDto eval = accessibilityService.getEvaluationById("EVAL-100");
        assertNotNull(eval);
        assertEquals("EVAL-100", eval.getEvaluationId());
        assertEquals("Console", eval.getPageName());
    }

    @Test
    @DisplayName("Scenario 10: createIssue persists issue with status OPEN and logs to ledger")
    void test10_createIssue_persistsIssueAndAuditLedger() {
        when(issueRepository.save(any(AccessibilityIssueEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateAccessibilityIssueRequest req = CreateAccessibilityIssueRequest.builder()
                .ruleId("RULE-1.4.3-CONTRAST")
                .wcagCriterion("1.4.3")
                .severity("CRITICAL")
                .componentName("ButtonFilter")
                .pageUrl("/jobs.html")
                .issueDescription("Low contrast text on button")
                .build();

        AccessibilityIssueDto issue = accessibilityService.createIssue(req, "sre@hyrrapp.io", "ROLE_SUPPORT_ADMIN");
        assertNotNull(issue);
        assertNotNull(issue.getIssueId());
        assertEquals("OPEN", issue.getStatus());
        assertEquals("CRITICAL", issue.getSeverity());
        assertEquals("ButtonFilter", issue.getComponentName());

        verify(issueRepository, times(1)).save(any(AccessibilityIssueEntity.class));
        verify(ledgerRepository, times(1)).save(any(AccessibilityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 11: createIssue enforces Auditor Zero-Mutation Guard rejecting ROLE_SUPPORT_QUALITY_AUDITOR")
    void test11_createIssue_auditorZeroMutationGuard_throwsException() {
        CreateAccessibilityIssueRequest req = CreateAccessibilityIssueRequest.builder()
                .ruleId("RULE-1.1.1-IMG-ALT")
                .wcagCriterion("1.1.1")
                .componentName("Logo")
                .pageUrl("/home.html")
                .issueDescription("Missing alt")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                accessibilityService.createIssue(req, "auditor@hyrrapp.io", "ROLE_SUPPORT_QUALITY_AUDITOR"));
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
        verify(issueRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 12: remediateIssue updates issue status to RESOLVED and records remediation")
    void test12_remediateIssue_updatesStatusToResolved() {
        AccessibilityIssueEntity existing = AccessibilityIssueEntity.builder()
                .issueId("ISSUE-100").status("OPEN").build();
        when(issueRepository.findByIssueId("ISSUE-100")).thenReturn(Optional.of(existing));
        when(issueRepository.save(any(AccessibilityIssueEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(remediationRepository.save(any(AccessibilityRemediationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RemediateIssueRequest req = RemediateIssueRequest.builder()
                .remediationSummary("Applied contrast fix and 44px min-height")
                .verificationMethod("AUTOMATED_RETEST")
                .build();

        AccessibilityRemediationDto rem = accessibilityService.remediateIssue("ISSUE-100", req, "engineer@hyrrapp.io", "ROLE_ADMIN");
        assertNotNull(rem);
        assertEquals("ISSUE-100", rem.getIssueId());
        assertEquals("APPLIED", rem.getRemediationStatus());
        assertEquals("RESOLVED", existing.getStatus());

        verify(remediationRepository, times(1)).save(any(AccessibilityRemediationEntity.class));
        verify(ledgerRepository, times(1)).save(any(AccessibilityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 13: verifyIssue transitions issue status to VERIFIED and marks remediation verified")
    void test13_verifyIssue_updatesStatusToVerified() {
        AccessibilityIssueEntity existing = AccessibilityIssueEntity.builder()
                .issueId("ISSUE-200").status("RESOLVED").build();
        when(issueRepository.findByIssueId("ISSUE-200")).thenReturn(Optional.of(existing));
        when(issueRepository.save(any(AccessibilityIssueEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccessibilityRemediationEntity rem = AccessibilityRemediationEntity.builder()
                .remediationId("REM-1").issueId("ISSUE-200").remediationStatus("APPLIED").build();
        when(remediationRepository.findByIssueId("ISSUE-200")).thenReturn(List.of(rem));

        VerifyIssueRequest req = VerifyIssueRequest.builder()
                .verifiedBy("qa.lead@hyrrapp.io")
                .verificationMethod("SCREEN_READER_NVDA")
                .build();

        AccessibilityIssueDto verified = accessibilityService.verifyIssue("ISSUE-200", req, "qa.lead@hyrrapp.io", "ROLE_ADMIN");
        assertNotNull(verified);
        assertEquals("VERIFIED", verified.getStatus());
        assertEquals("VERIFIED", rem.getRemediationStatus());

        verify(issueRepository, times(1)).save(existing);
        verify(remediationRepository, times(1)).save(rem);
        verify(ledgerRepository, times(1)).save(any(AccessibilityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 14: getUserPreference returns existing preferences for user")
    void test14_getUserPreference_returnsExistingPreferences() {
        AccessibilityUserPreferenceEntity pref = AccessibilityUserPreferenceEntity.builder()
                .preferenceId("PREF-1")
                .username("test.user@hyrrapp.io")
                .contrastMode("HIGH_CONTRAST")
                .textScalePercent(150)
                .reducedMotionOverride("ENABLED")
                .fontPreference("OPENDYSLEXIC")
                .build();
        when(preferenceRepository.findByUsername("test.user@hyrrapp.io")).thenReturn(Optional.of(pref));

        AccessibilityUserPreferenceDto dto = accessibilityService.getUserPreference("test.user@hyrrapp.io");
        assertNotNull(dto);
        assertEquals("HIGH_CONTRAST", dto.getContrastMode());
        assertEquals(150, dto.getTextScalePercent());
        assertEquals("ENABLED", dto.getReducedMotionOverride());
        assertEquals("OPENDYSLEXIC", dto.getFontPreference());
    }

    @Test
    @DisplayName("Scenario 15: getUserPreference returns default preferences if not configured")
    void test15_getUserPreference_returnsDefaultIfNotFound() {
        when(preferenceRepository.findByUsername("new.user@hyrrapp.io")).thenReturn(Optional.empty());

        AccessibilityUserPreferenceDto dto = accessibilityService.getUserPreference("new.user@hyrrapp.io");
        assertNotNull(dto);
        assertEquals("STANDARD", dto.getContrastMode());
        assertEquals(100, dto.getTextScalePercent());
        assertEquals("SYSTEM", dto.getReducedMotionOverride());
        assertEquals("DEFAULT", dto.getFontPreference());
    }

    @Test
    @DisplayName("Scenario 16: saveUserPreference persists settings and logs to ledger")
    void test16_saveUserPreference_persistsAndRecordsLedger() {
        when(preferenceRepository.findByUsername("user@hyrrapp.io")).thenReturn(Optional.empty());
        when(preferenceRepository.save(any(AccessibilityUserPreferenceEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SaveUserPreferenceRequest req = SaveUserPreferenceRequest.builder()
                .username("user@hyrrapp.io")
                .contrastMode("HIGH_CONTRAST")
                .textScalePercent(125)
                .reducedMotionOverride("ENABLED")
                .fontPreference("HIGH_LEGIBILITY")
                .build();

        AccessibilityUserPreferenceDto saved = accessibilityService.saveUserPreference(req, "user@hyrrapp.io", "ROLE_USER");
        assertNotNull(saved);
        assertEquals("HIGH_CONTRAST", saved.getContrastMode());
        assertEquals(125, saved.getTextScalePercent());
        assertEquals("HIGH_LEGIBILITY", saved.getFontPreference());

        verify(preferenceRepository, times(1)).save(any(AccessibilityUserPreferenceEntity.class));
        verify(ledgerRepository, times(1)).save(any(AccessibilityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 17: saveUserPreference enforces Auditor Zero-Mutation Guard")
    void test17_saveUserPreference_auditorZeroMutationGuard_throwsException() {
        SaveUserPreferenceRequest req = SaveUserPreferenceRequest.builder()
                .username("auditor@hyrrapp.io")
                .contrastMode("INVERTED")
                .build();

        SecurityException ex = assertThrows(SecurityException.class, () ->
                accessibilityService.saveUserPreference(req, "auditor@hyrrapp.io", "ROLE_SUPPORT_AUDITOR"));
        assertTrue(ex.getMessage().contains("Auditor Zero-Mutation Guard"));
        verify(preferenceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario 18: getAuditLedger returns immutable audit log ordered by date desc")
    void test18_getAuditLedger_returnsImmutableAuditTrail() {
        AccessibilityAuditLedgerEntity l1 = AccessibilityAuditLedgerEntity.builder()
                .eventId("LEDGER-1").entityId("EVAL-1").action("SCAN_COMPLETED")
                .sha256Checksum("abcdef123456").createdAt(Instant.now()).build();
        when(ledgerRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(l1));

        List<AccessibilityAuditLedgerDto> list = accessibilityService.getAuditLedger();
        assertEquals(1, list.size());
        assertEquals("LEDGER-1", list.get(0).getEventId());
        assertEquals("SCAN_COMPLETED", list.get(0).getAction());
        assertEquals("abcdef123456", list.get(0).getSha256Checksum());
    }
}

