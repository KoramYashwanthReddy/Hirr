package com.hyrrapp.modules.fraudgovernance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudgovernance.dto.*;
import com.hyrrapp.modules.fraudgovernance.entity.*;
import com.hyrrapp.modules.fraudgovernance.model.*;
import com.hyrrapp.modules.fraudgovernance.repository.*;
import com.hyrrapp.modules.fraudgovernance.service.impl.FraudRuleGovernanceServiceImpl;
import com.hyrrapp.modules.fraudqueue.entity.FraudCaseDecisionEntity;
import com.hyrrapp.modules.fraudqueue.entity.FraudInvestigationCaseEntity;
import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import com.hyrrapp.modules.fraudqueue.repository.FraudCaseAlertRepository;
import com.hyrrapp.modules.fraudqueue.repository.FraudCaseDecisionRepository;
import com.hyrrapp.modules.fraudqueue.repository.FraudInvestigationCaseRepository;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.repository.ReferralRiskAssessmentRepository;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 27: Fraud Rule Governance Service Tests")
class FraudRuleGovernanceServiceTest {

    @Mock
    private FraudRuleDefinitionRepository ruleDefinitionRepository;
    @Mock
    private FraudRuleVersionRepository ruleVersionRepository;
    @Mock
    private FraudRuleApprovalRepository ruleApprovalRepository;
    @Mock
    private FraudRuleActivationRepository ruleActivationRepository;
    @Mock
    private FraudRuleValidationRunRepository validationRunRepository;
    @Mock
    private FraudThresholdCalibrationRepository calibrationRepository;
    @Mock
    private FraudDetectionMonitoringEventRepository monitoringEventRepository;
    @Mock
    private FraudInvestigationCaseRepository investigationCaseRepository;
    @Mock
    private FraudCaseDecisionRepository caseDecisionRepository;
    @Mock
    private FraudCaseAlertRepository caseAlertRepository;
    @Mock
    private ReferralRiskAssessmentRepository riskAssessmentRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;
    @Mock
    private ReferralTenantIsolationService tenantIsolationService;
    @Mock
    private ReferralAuditService auditService;
    @Mock
    private Authentication authentication;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private FraudRuleGovernanceServiceImpl governanceService;
    private UserPrincipal authorPrincipal;
    private UserPrincipal approverPrincipal;

    @BeforeEach
    void setUp() {
        governanceService = new FraudRuleGovernanceServiceImpl(
                ruleDefinitionRepository,
                ruleVersionRepository,
                ruleApprovalRepository,
                ruleActivationRepository,
                validationRunRepository,
                calibrationRepository,
                monitoringEventRepository,
                investigationCaseRepository,
                caseDecisionRepository,
                caseAlertRepository,
                riskAssessmentRepository,
                authorizationService,
                tenantIsolationService,
                auditService,
                objectMapper
        );

        authorPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("author@example.com")
                .role(Role.ADMIN)
                .build();

        approverPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("approver@example.com")
                .role(Role.ADMIN)
                .build();
    }

    @Test
    @DisplayName("Create Rule - Successfully creates rule and initial version v1")
    void testCreateRuleSuccess() {
        when(authentication.getPrincipal()).thenReturn(authorPrincipal);
        when(ruleDefinitionRepository.findByRuleCode("RULE_NEW")).thenReturn(Optional.empty());

        FraudRuleDefinitionEntity savedDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_NEW")
                .ruleName("New Detection Rule")
                .category(RuleCategory.COMBINED_RISK_SCORING)
                .sourceModule("MODULE_27")
                .status(RuleStatus.ACTIVE)
                .platformWide(true)
                .build();
        when(ruleDefinitionRepository.save(any(FraudRuleDefinitionEntity.class))).thenReturn(savedDef);

        FraudRuleVersionEntity savedVer = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(savedDef)
                .versionNumber(1)
                .status(RuleStatus.ACTIVE)
                .configJson("{\"threshold\":50}")
                .authorUserId(101L)
                .build();
        when(ruleVersionRepository.save(any(FraudRuleVersionEntity.class))).thenReturn(savedVer);

        CreateRuleRequest request = CreateRuleRequest.builder()
                .ruleCode("RULE_NEW")
                .ruleName("New Detection Rule")
                .category(RuleCategory.COMBINED_RISK_SCORING)
                .sourceModule("MODULE_27")
                .platformWide(true)
                .initialConfigJson("{\"threshold\":50}")
                .initialChangeRationale("Initial seed")
                .build();

        FraudRuleDefinitionDto result = governanceService.createRule(authentication, request);

        assertNotNull(result);
        assertEquals("RULE_NEW", result.getRuleCode());
        verify(ruleDefinitionRepository).save(any(FraudRuleDefinitionEntity.class));
        verify(ruleVersionRepository).save(any(FraudRuleVersionEntity.class));
    }

    @Test
    @DisplayName("Create Rule - Throws validation exception if ruleCode already exists")
    void testCreateRuleDuplicateCodeThrows() {
        when(authentication.getPrincipal()).thenReturn(authorPrincipal);
        when(ruleDefinitionRepository.findByRuleCode("RULE_DUP"))
                .thenReturn(Optional.of(new FraudRuleDefinitionEntity()));

        CreateRuleRequest request = CreateRuleRequest.builder()
                .ruleCode("RULE_DUP")
                .ruleName("Duplicate Rule")
                .category(RuleCategory.COMBINED_RISK_SCORING)
                .sourceModule("MODULE_27")
                .platformWide(true)
                .initialConfigJson("{\"threshold\":50}")
                .initialChangeRationale("Duplicate attempt")
                .build();

        assertThrows(ReferralValidationException.class, () ->
                governanceService.createRule(authentication, request));
    }

    @Test
    @DisplayName("Create Draft Version - Increments version number and creates DRAFT")
    void testCreateDraftVersionSuccess() {
        when(authentication.getPrincipal()).thenReturn(authorPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_TEST")
                .platformWide(true)
                .build();
        when(ruleDefinitionRepository.findByRuleCode("RULE_TEST")).thenReturn(Optional.of(ruleDef));
        when(ruleVersionRepository.findMaxVersionNumberByRuleId(1L)).thenReturn(1);

        FraudRuleVersionEntity draftVer = FraudRuleVersionEntity.builder()
                .id(11L)
                .ruleDefinition(ruleDef)
                .versionNumber(2)
                .status(RuleStatus.DRAFT)
                .configJson("{\"threshold\":60}")
                .authorUserId(101L)
                .build();
        when(ruleVersionRepository.save(any(FraudRuleVersionEntity.class))).thenReturn(draftVer);

        CreateRuleVersionRequest request = CreateRuleVersionRequest.builder()
                .configJson("{\"threshold\":60}")
                .changeSummary("Tuning threshold from 50 to 60")
                .changeRationale("Lower false positives")
                .build();

        FraudRuleVersionDto result = governanceService.createDraftVersion(authentication, "RULE_TEST", request);

        assertNotNull(result);
        assertEquals(2, result.getVersionNumber());
        assertEquals(RuleStatus.DRAFT, result.getStatus());
        verify(ruleVersionRepository).save(any(FraudRuleVersionEntity.class));
    }

    @Test
    @DisplayName("Compare Versions - Accurately calculates differences between versions")
    void testCompareVersionsDiff() {
        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_DIFF")
                .build();
        when(ruleDefinitionRepository.findByRuleCode("RULE_DIFF")).thenReturn(Optional.of(ruleDef));

        FraudRuleVersionEntity v1 = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(ruleDef)
                .versionNumber(1)
                .configJson("{\"threshold\":50, \"windowHours\":24}")
                .build();
        FraudRuleVersionEntity v2 = FraudRuleVersionEntity.builder()
                .id(11L)
                .ruleDefinition(ruleDef)
                .versionNumber(2)
                .configJson("{\"threshold\":65, \"windowHours\":24, \"enabled\":true}")
                .build();

        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 1)).thenReturn(Optional.of(v1));
        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 2)).thenReturn(Optional.of(v2));

        VersionDiffDto diff = governanceService.compareVersions(authentication, "RULE_DIFF", 1, 2);

        assertNotNull(diff);
        assertNotNull(diff.getDifferences());
    }

    @Test
    @DisplayName("Validation Run - Valid JSON configuration passes validation")
    void testValidateVersionSuccess() {
        when(authentication.getPrincipal()).thenReturn(authorPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_VAL")
                .build();
        FraudRuleVersionEntity version = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(ruleDef)
                .versionNumber(1)
                .status(RuleStatus.DRAFT)
                .configJson("{\"threshold\":50}")
                .build();

        when(ruleDefinitionRepository.findByRuleCode("RULE_VAL")).thenReturn(Optional.of(ruleDef));
        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 1)).thenReturn(Optional.of(version));
        when(validationRunRepository.save(any(FraudRuleValidationRunEntity.class))).thenAnswer(i -> {
            FraudRuleValidationRunEntity run = i.getArgument(0);
            run.setId(99L);
            return run;
        });

        ValidateRuleVersionRequest req = ValidateRuleVersionRequest.builder()
                .validationType(ValidationType.DRY_RUN)
                .build();

        RuleValidationResultDto result = governanceService.validateVersion(authentication, "RULE_VAL", 1, req);

        assertNotNull(result);
        assertEquals(ValidationStatus.PASSED, result.getStatus());
    }

    @Test
    @DisplayName("Dual-Control Approval - Author cannot approve their own version (Separation of Duties)")
    void testApproveVersionSelfApprovalThrows() {
        when(authentication.getPrincipal()).thenReturn(authorPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_SEC")
                .build();
        FraudRuleVersionEntity version = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(ruleDef)
                .versionNumber(2)
                .status(RuleStatus.VALIDATION_PENDING)
                .authorUserId(101L) // Same as authorPrincipal.getId()
                .build();

        when(ruleDefinitionRepository.findByRuleCode("RULE_SEC")).thenReturn(Optional.of(ruleDef));
        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 2)).thenReturn(Optional.of(version));

        ApproveVersionRequest req = ApproveVersionRequest.builder()
                .decision("APPROVED")
                .decisionNotes("Trying to approve my own rule")
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                governanceService.approveVersion(authentication, "RULE_SEC", 2, req));
        assertTrue(ex.getMessage().contains("Dual-control violation"));
    }

    @Test
    @DisplayName("Dual-Control Approval - Distinct approver succeeds")
    void testApproveVersionDistinctApproverSuccess() {
        when(authentication.getPrincipal()).thenReturn(approverPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_SEC")
                .build();
        FraudRuleVersionEntity version = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(ruleDef)
                .versionNumber(2)
                .status(RuleStatus.VALIDATION_PENDING)
                .authorUserId(101L) // Author is 101L, approver is 102L
                .build();

        when(ruleDefinitionRepository.findByRuleCode("RULE_SEC")).thenReturn(Optional.of(ruleDef));
        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 2)).thenReturn(Optional.of(version));
        when(ruleVersionRepository.save(any(FraudRuleVersionEntity.class))).thenAnswer(i -> i.getArgument(0));

        ApproveVersionRequest req = ApproveVersionRequest.builder()
                .decision("APPROVED")
                .decisionNotes("Verified thresholds and dry run simulation passes")
                .build();

        FraudRuleVersionDto result = governanceService.approveVersion(authentication, "RULE_SEC", 2, req);

        assertNotNull(result);
        assertEquals(RuleStatus.APPROVED, result.getStatus());
        verify(ruleApprovalRepository).save(any(FraudRuleApprovalEntity.class));
    }

    @Test
    @DisplayName("Atomic Activation - Retires previous active version and activates candidate")
    void testActivateVersionSuccess() {
        when(authentication.getPrincipal()).thenReturn(approverPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_ACT")
                .currentActiveVersionId(10L)
                .platformWide(true)
                .status(RuleStatus.ACTIVE)
                .build();

        FraudRuleVersionEntity candidateVer = FraudRuleVersionEntity.builder()
                .id(12L)
                .ruleDefinition(ruleDef)
                .versionNumber(2)
                .status(RuleStatus.APPROVED)
                .build();

        FraudRuleVersionEntity oldVer = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(ruleDef)
                .versionNumber(1)
                .status(RuleStatus.ACTIVE)
                .build();

        when(ruleDefinitionRepository.findByRuleCode("RULE_ACT")).thenReturn(Optional.of(ruleDef));
        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 2)).thenReturn(Optional.of(candidateVer));
        when(ruleVersionRepository.findById(10L)).thenReturn(Optional.of(oldVer));

        when(ruleDefinitionRepository.save(any(FraudRuleDefinitionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(ruleVersionRepository.save(any(FraudRuleVersionEntity.class))).thenAnswer(i -> i.getArgument(0));

        ActivateVersionRequest req = ActivateVersionRequest.builder()
                .reason("Production threshold deployment")
                .build();

        FraudRuleDefinitionDto result = governanceService.activateVersion(authentication, "RULE_ACT", 2, req);

        assertNotNull(result);
        assertEquals(RuleStatus.RETIRED, oldVer.getStatus());
        assertEquals(RuleStatus.ACTIVE, candidateVer.getStatus());
        verify(ruleActivationRepository).save(any(FraudRuleActivationEntity.class));
    }

    @Test
    @DisplayName("Safe Rollback - Reverts to target version and records ROLLBACK activation")
    void testRollbackRuleSuccess() {
        when(authentication.getPrincipal()).thenReturn(approverPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("RULE_ROLL")
                .currentActiveVersionId(12L)
                .platformWide(true)
                .status(RuleStatus.ACTIVE)
                .build();

        FraudRuleVersionEntity targetVer = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(ruleDef)
                .versionNumber(1)
                .status(RuleStatus.RETIRED)
                .build();

        FraudRuleVersionEntity currentVer = FraudRuleVersionEntity.builder()
                .id(12L)
                .ruleDefinition(ruleDef)
                .versionNumber(2)
                .status(RuleStatus.ACTIVE)
                .build();

        when(ruleDefinitionRepository.findByRuleCode("RULE_ROLL")).thenReturn(Optional.of(ruleDef));
        when(ruleVersionRepository.findByRuleDefinitionIdAndVersionNumber(1L, 1)).thenReturn(Optional.of(targetVer));
        when(ruleVersionRepository.findById(12L)).thenReturn(Optional.of(currentVer));

        when(ruleDefinitionRepository.save(any(FraudRuleDefinitionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(ruleVersionRepository.save(any(FraudRuleVersionEntity.class))).thenAnswer(i -> i.getArgument(0));

        RollbackRuleRequest req = RollbackRuleRequest.builder()
                .targetVersionNumber(1)
                .rollbackReason("Anomaly detected in v2, rolling back to stable v1")
                .build();

        FraudRuleDefinitionDto result = governanceService.rollbackRule(authentication, "RULE_ROLL", req);

        assertNotNull(result);
        assertEquals(RuleStatus.ROLLED_BACK, currentVer.getStatus());
        assertEquals(RuleStatus.ACTIVE, targetVer.getStatus());
        verify(ruleActivationRepository).save(argThat(a -> a.getActivationType() == ActivationType.ROLLBACK));
    }

    @Test
    @DisplayName("Threshold Calibration - Flags sample size warning when evaluated cases < 10 (Quality Guardrail)")
    void testThresholdCalibrationSampleSizeWarning() {
        when(authentication.getPrincipal()).thenReturn(authorPrincipal);

        FraudRuleDefinitionEntity ruleDef = FraudRuleDefinitionEntity.builder()
                .id(1L)
                .ruleCode("VELOCITY_MAX_PER_HOUR")
                .build();
        when(ruleDefinitionRepository.findByRuleCode("VELOCITY_MAX_PER_HOUR")).thenReturn(Optional.of(ruleDef));

        // Stub decisions with fewer than 10 cases (5 cases)
        List<FraudCaseDecisionEntity> decisions = new ArrayList<>();
        FraudInvestigationCaseEntity mockCase = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .companyId(10L)
                .build();

        for (int i = 0; i < 5; i++) {
            decisions.add(FraudCaseDecisionEntity.builder()
                    .id((long) i)
                    .investigationCase(mockCase)
                    .decisionType(DecisionType.POLICY_VIOLATION_CONFIRMED)
                    .decidedAt(LocalDateTime.now().minusDays(2))
                    .build());
        }
        when(caseDecisionRepository.findAll()).thenReturn(decisions);
        when(caseDecisionRepository.count()).thenReturn(5L);
        when(calibrationRepository.save(any(FraudThresholdCalibrationEntity.class)))
                .thenAnswer(i -> i.getArgument(0));

        CalibrateThresholdRequest req = CalibrateThresholdRequest.builder()
                .candidateThresholdName("MAX_HOURLY_ATTEMPTS")
                .candidateThresholdValue(15.0)
                .evaluationPeriodDays(30)
                .companyId(10L)
                .build();

        ThresholdCalibrationResultDto result = governanceService.calibrateThreshold(authentication, "VELOCITY_MAX_PER_HOUR", req);

        assertNotNull(result);
        assertNotNull(result.getSampleSizeWarning());
        assertTrue(result.getSampleSizeWarning().contains("Insufficient reviewed case samples"));
    }

    @Test
    @DisplayName("Effectiveness Analytics - Aggregates false positive and confirmed violation rates")
    void testGetEffectivenessAnalytics() {
        FraudInvestigationCaseEntity mockCase = FraudInvestigationCaseEntity.builder()
                .id(1L)
                .companyId(10L)
                .build();

        List<FraudCaseDecisionEntity> decisions = new ArrayList<>();
        // 12 decisions: 3 false positives, 9 confirmed violations
        for (int i = 0; i < 3; i++) {
            decisions.add(FraudCaseDecisionEntity.builder()
                    .id((long) i)
                    .investigationCase(mockCase)
                    .decisionType(DecisionType.FALSE_POSITIVE)
                    .decidedAt(LocalDateTime.now().minusDays(5))
                    .build());
        }
        for (int i = 3; i < 12; i++) {
            decisions.add(FraudCaseDecisionEntity.builder()
                    .id((long) i)
                    .investigationCase(mockCase)
                    .decisionType(DecisionType.POLICY_VIOLATION_CONFIRMED)
                    .decidedAt(LocalDateTime.now().minusDays(5))
                    .build());
        }
        when(caseDecisionRepository.findAll()).thenReturn(decisions);
        when(investigationCaseRepository.findAll()).thenReturn(Collections.emptyList());
        when(investigationCaseRepository.count()).thenReturn(16L);
        when(caseAlertRepository.count()).thenReturn(20L);
        when(riskAssessmentRepository.count()).thenReturn(50L);

        DetectionEffectivenessDto eff = governanceService.getEffectivenessAnalytics(authentication, 10L, 30);

        assertNotNull(eff);
        assertEquals(12, eff.getReviewedCasesCount());
        assertEquals(3, eff.getFalsePositivesCount());
        assertEquals(9, eff.getConfirmedViolationsCount());
        assertEquals(0.25, eff.getFalsePositiveRate(), 0.001);
        assertEquals(0.75, eff.getConfirmedViolationRate(), 0.001);
        assertNull(eff.getDataQualityWarning()); // Sample >= 10, no warning
    }

    @Test
    @DisplayName("Platform Rule Governance - Platform admin can create platform-level rule")
    void testPlatformAdminCanCreatePlatformRule() {
        UserPrincipal platformAdmin = UserPrincipal.builder()
                .id(1L)
                .email("admin@platform.com")
                .role(Role.SUPER_ADMIN)
                .build();
        when(authentication.getPrincipal()).thenReturn(platformAdmin);
        when(ruleDefinitionRepository.findByRuleCode("GLOBAL_RULE")).thenReturn(Optional.empty());

        FraudRuleDefinitionEntity savedDef = FraudRuleDefinitionEntity.builder()
                .id(100L)
                .ruleCode("GLOBAL_RULE")
                .platformWide(true)
                .status(RuleStatus.ACTIVE)
                .build();
        when(ruleDefinitionRepository.save(any(FraudRuleDefinitionEntity.class))).thenReturn(savedDef);

        FraudRuleVersionEntity savedVer = FraudRuleVersionEntity.builder()
                .id(10L)
                .ruleDefinition(savedDef)
                .versionNumber(1)
                .status(RuleStatus.ACTIVE)
                .configJson("{\"threshold\":50}")
                .authorUserId(1L)
                .build();
        when(ruleVersionRepository.save(any(FraudRuleVersionEntity.class))).thenReturn(savedVer);

        CreateRuleRequest request = CreateRuleRequest.builder()
                .ruleCode("GLOBAL_RULE")
                .ruleName("Global Rule")
                .category(RuleCategory.COORDINATED_FRAUD_RING)
                .sourceModule("MODULE_25")
                .platformWide(true)
                .initialConfigJson("{\"threshold\":50}")
                .initialChangeRationale("Global fraud detection")
                .build();

        FraudRuleDefinitionDto result = governanceService.createRule(authentication, request);
        assertNotNull(result);
    }
}
