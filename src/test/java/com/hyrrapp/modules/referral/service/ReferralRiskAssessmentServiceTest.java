package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.impl.ReferralRiskAssessmentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 19: Referral Risk Scoring & Explainable Fraud Assessment Engine Service Tests")
class ReferralRiskAssessmentServiceTest {

    @Mock
    private ReferralRiskAssessmentRepository riskAssessmentRepository;

    @Mock
    private ReferralRiskFindingRepository riskFindingRepository;

    @Mock
    private ReferralRiskRuleRepository riskRuleRepository;

    @Mock
    private ReferralRiskPolicyVersionRepository riskPolicyRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private ReferralAttributionConflictRepository attributionConflictRepository;

    @Mock
    private ReferralAttributionRepository attributionRepository;

    @Mock
    private ReferralShareInteractionRepository shareInteractionRepository;

    @Mock
    private ReferralIdentityEvaluationRepository identityEvaluationRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralRiskAssessmentServiceImpl riskService;

    private UserPrincipal recruiterPrincipal;
    private UserPrincipal adminPrincipal;
    private ReferralSubmissionEntity sampleSubmission;
    private ReferralRiskPolicyVersionEntity standardPolicy;
    private List<ReferralRiskRuleEntity> standardRules;

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@company.com")
                .firstName("Recruiter")
                .lastName("One")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .firstName("Super")
                .lastName("Admin")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        lenient().when(tenantIsolationService.resolveTrustedTenantContext(any(), any()))
                .thenAnswer(inv -> {
                    Long cId = inv.getArgument(1) != null ? inv.getArgument(1) : 10L;
                    return TenantContextDescriptor.builder().tenantId(cId).build();
                });
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any()))
                .thenReturn(true);
        lenient().when(authorizationService.hasPermission(any(), any()))
                .thenReturn(true);

        sampleSubmission = ReferralSubmissionEntity.builder()
                .id(50L)
                .companyId(10L)
                .campaignId(100L)
                .candidateEmail("candidate@test.com")
                .candidateUserId(500L)
                .referrerUserId(200L)
                .referralLinkId(300L)
                .submissionStatus(ReferralStatus.SUBMITTED)
                .submittedAt(LocalDateTime.now())
                .build();

        standardPolicy = ReferralRiskPolicyVersionEntity.builder()
                .policyCode("RISK-POL-V1")
                .versionNumber(1)
                .maxPermittedScore(100)
                .lowThreshold(24)
                .mediumThreshold(49)
                .highThreshold(74)
                .criticalThreshold(100)
                .humanReviewThreshold(50)
                .status("PUBLISHED")
                .algorithmVersion("DETERMINISTIC_WEIGHTED_CLAMP_V1")
                .build();

        standardRules = List.of(
                ReferralRiskRuleEntity.builder().id(1L).ruleCode("ATTR_CONFLICT_UNRESOLVED").ruleName("Unresolved Conflict").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(30).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().id(2L).ruleCode("ATTR_CONFLICT_OVERRULED").ruleName("Overruled Conflict").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().id(3L).ruleCode("CAMPAIGN_NOT_APPROVED_ACTIVITY").ruleName("Unapproved Campaign").category(RiskRuleCategory.CAMPAIGN_COMPLIANCE).weight(25).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().id(4L).ruleCode("UNLINKED_ATTRIBUTION_LINEAGE").ruleName("Missing Lineage").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(15).severity(RiskSeverity.LOW).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().id(5L).ruleCode("COOLING_OFF_SUSPICION").ruleName("Cooling Off Proximity").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().id(6L).ruleCode("MULTI_CHANNEL_BURST_CLAIMS").ruleName("Multi Channel Burst").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(15).severity(RiskSeverity.LOW).enabled(true).ruleVersion(1).build()
        );
    }

    @Test
    @DisplayName("Should evaluate clean referral with no risk indicators matching: score 0, LOW, ALLOW")
    void shouldAssessCleanReferralAsLowRisk() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(50L)).thenReturn(Optional.of(sampleSubmission));
        when(riskPolicyRepository.findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")).thenReturn(Optional.of(standardPolicy));
        when(riskRuleRepository.findByEnabledTrueOrderByWeightDesc()).thenReturn(standardRules);

        // All clean dependencies
        when(attributionConflictRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(Collections.emptyList());
        when(attributionConflictRepository.findByCompanyIdAndCandidateUserId(10L, 500L)).thenReturn(Collections.emptyList());
        when(referralCampaignRepository.findById(100L)).thenReturn(Optional.of(ReferralCampaignEntity.builder().id(100L).status(ReferralCampaignStatus.ACTIVE).build()));
        when(attributionRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(ReferralAttributionEntity.builder().id(1L).build()));
        when(referralSubmissionRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(sampleSubmission));
        when(shareInteractionRepository.countByCompanyIdAndCampaignId(10L, 100L)).thenReturn(2L);

        when(riskAssessmentRepository.save(any(ReferralRiskAssessmentEntity.class)))
                .thenAnswer(inv -> {
                    ReferralRiskAssessmentEntity e = inv.getArgument(0);
                    e.setId(777L);
                    return e;
                });

        ReferralRiskAssessmentDto result = riskService.assessReferralRisk(authentication, 10L, 50L, null);

        assertThat(result).isNotNull();
        assertThat(result.getRiskScore()).isEqualTo(0);
        assertThat(result.getRiskCategory()).isEqualTo(RiskCategory.LOW);
        assertThat(result.getRecommendedAction()).isEqualTo(RiskRecommendedAction.ALLOW);
        assertThat(result.getRequiresHumanReview()).isFalse();
        assertThat(result.getFindings()).isEmpty();
        assertThat(result.getExplanationSummary()).contains("No risk indicators matched");
    }

    @Test
    @DisplayName("Should flag single matched high-severity risk rule: score 30, MEDIUM, review required")
    void shouldAssessSingleRiskRuleMatch() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(50L)).thenReturn(Optional.of(sampleSubmission));
        when(riskPolicyRepository.findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")).thenReturn(Optional.of(standardPolicy));
        when(riskRuleRepository.findByEnabledTrueOrderByWeightDesc()).thenReturn(standardRules);

        // One conflict present in DETECTED status
        ReferralAttributionConflictEntity conflict = ReferralAttributionConflictEntity.builder()
                .id(99L)
                .status(ConflictStatus.DETECTED)
                .build();
        when(attributionConflictRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(conflict));
        when(attributionConflictRepository.findByCompanyIdAndCandidateUserId(10L, 500L)).thenReturn(Collections.emptyList());

        when(referralCampaignRepository.findById(100L)).thenReturn(Optional.of(ReferralCampaignEntity.builder().id(100L).status(ReferralCampaignStatus.ACTIVE).build()));
        when(attributionRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(ReferralAttributionEntity.builder().id(1L).build()));
        when(referralSubmissionRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(sampleSubmission));
        when(shareInteractionRepository.countByCompanyIdAndCampaignId(10L, 100L)).thenReturn(1L);

        when(riskAssessmentRepository.save(any(ReferralRiskAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralRiskAssessmentDto result = riskService.assessReferralRisk(authentication, 10L, 50L, null);

        assertThat(result.getRiskScore()).isEqualTo(30);
        assertThat(result.getRiskCategory()).isEqualTo(RiskCategory.MEDIUM);
        // High severity finding requires human review
        assertThat(result.getRequiresHumanReview()).isTrue();
        assertThat(result.getFindings()).hasSize(1);
        assertThat(result.getFindings().getFirst().getRuleCode()).isEqualTo("ATTR_CONFLICT_UNRESOLVED");
        assertThat(result.getFindings().getFirst().getScoreContribution()).isEqualTo(30);
    }

    @Test
    @DisplayName("Should calculate multiple matched rules: 30 + 25 = 55, HIGH, review required")
    void shouldAssessMultipleRiskRulesMatch() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(50L)).thenReturn(Optional.of(sampleSubmission));
        when(riskPolicyRepository.findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")).thenReturn(Optional.of(standardPolicy));
        when(riskRuleRepository.findByEnabledTrueOrderByWeightDesc()).thenReturn(standardRules);

        // Unresolved conflict (+30)
        ReferralAttributionConflictEntity conflict = ReferralAttributionConflictEntity.builder()
                .id(99L)
                .status(ConflictStatus.PENDING_REVIEW)
                .build();
        when(attributionConflictRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(conflict));
        when(attributionConflictRepository.findByCompanyIdAndCandidateUserId(10L, 500L)).thenReturn(Collections.emptyList());

        // Unapproved campaign (+25)
        when(referralCampaignRepository.findById(100L)).thenReturn(Optional.of(ReferralCampaignEntity.builder().id(100L).status(ReferralCampaignStatus.DRAFT).build()));
        when(attributionRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(ReferralAttributionEntity.builder().id(1L).build()));
        when(referralSubmissionRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com")).thenReturn(List.of(sampleSubmission));
        when(shareInteractionRepository.countByCompanyIdAndCampaignId(10L, 100L)).thenReturn(1L);

        when(riskAssessmentRepository.save(any(ReferralRiskAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralRiskAssessmentDto result = riskService.assessReferralRisk(authentication, 10L, 50L, null);

        assertThat(result.getRiskScore()).isEqualTo(55);
        assertThat(result.getRiskCategory()).isEqualTo(RiskCategory.HIGH);
        assertThat(result.getRecommendedAction()).isEqualTo(RiskRecommendedAction.REQUIRE_REVIEW);
        assertThat(result.getRequiresHumanReview()).isTrue();
        assertThat(result.getFindings()).hasSize(2);
    }

    @Test
    @DisplayName("Should enforce deterministic clamping: sum of matched rules exceeding 100 clamped to 100, CRITICAL")
    void shouldClampScoreToMaxPermitted() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(50L)).thenReturn(Optional.of(sampleSubmission));
        when(riskPolicyRepository.findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")).thenReturn(Optional.of(standardPolicy));

        // High weight rules: 60 + 50 = 110 raw score
        List<ReferralRiskRuleEntity> customRules = List.of(
                ReferralRiskRuleEntity.builder().ruleCode("ATTR_CONFLICT_UNRESOLVED").weight(60).severity(RiskSeverity.CRITICAL).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("CAMPAIGN_NOT_APPROVED_ACTIVITY").weight(50).severity(RiskSeverity.CRITICAL).enabled(true).ruleVersion(1).build()
        );
        when(riskRuleRepository.findByEnabledTrueOrderByWeightDesc()).thenReturn(customRules);

        when(attributionConflictRepository.findByCompanyIdAndCandidateEmail(10L, "candidate@test.com"))
                .thenReturn(List.of(ReferralAttributionConflictEntity.builder().status(ConflictStatus.DETECTED).build()));
        when(attributionConflictRepository.findByCompanyIdAndCandidateUserId(10L, 500L)).thenReturn(Collections.emptyList());
        when(referralCampaignRepository.findById(100L)).thenReturn(Optional.of(ReferralCampaignEntity.builder().status(ReferralCampaignStatus.CANCELLED).build()));

        when(riskAssessmentRepository.save(any(ReferralRiskAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralRiskAssessmentDto result = riskService.assessReferralRisk(authentication, 10L, 50L, null);

        assertThat(result.getRiskScore()).isEqualTo(100);
        assertThat(result.getRiskCategory()).isEqualTo(RiskCategory.CRITICAL);
        assertThat(result.getRecommendedAction()).isEqualTo(RiskRecommendedAction.REQUIRE_REVIEW);
        assertThat(result.getRequiresHumanReview()).isTrue();
    }

    @Test
    @DisplayName("Should assign INSUFFICIENT_DATA and require review when candidate email is missing")
    void shouldHandleMissingEssentialEvidence() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        ReferralSubmissionEntity corruptSubmission = ReferralSubmissionEntity.builder()
                .id(51L)
                .companyId(10L)
                .candidateEmail(null) // Missing essential evidence
                .submissionStatus(ReferralStatus.SUBMITTED)
                .build();

        when(referralSubmissionRepository.findById(51L)).thenReturn(Optional.of(corruptSubmission));
        when(riskPolicyRepository.findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")).thenReturn(Optional.of(standardPolicy));
        when(riskRuleRepository.findByEnabledTrueOrderByWeightDesc()).thenReturn(standardRules);
        when(riskAssessmentRepository.save(any(ReferralRiskAssessmentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralRiskAssessmentDto result = riskService.assessReferralRisk(authentication, 10L, 51L, null);

        assertThat(result.getRiskCategory()).isEqualTo(RiskCategory.INSUFFICIENT_DATA);
        assertThat(result.getRiskScore()).isEqualTo(0);
        assertThat(result.getRequiresHumanReview()).isTrue();
        assertThat(result.getExplanationSummary()).contains("missing candidate contact information");
    }

    @Test
    @DisplayName("Idempotency: should return existing assessment when idempotencyKey matches")
    void shouldReturnExistingIdempotentAssessment() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        ReferralRiskAssessmentEntity existing = ReferralRiskAssessmentEntity.builder()
                .id(123L)
                .assessmentReference("RRA-EXISTING-1")
                .companyId(10L)
                .referralId(50L)
                .riskScore(45)
                .riskCategory(RiskCategory.MEDIUM)
                .idempotencyKey("idem-risk-key-001")
                .build();

        when(riskAssessmentRepository.findByIdempotencyKeyAndCompanyId("idem-risk-key-001", 10L))
                .thenReturn(Optional.of(existing));

        AssessReferralRiskRequest request = AssessReferralRiskRequest.builder()
                .idempotencyKey("idem-risk-key-001")
                .build();

        ReferralRiskAssessmentDto result = riskService.assessReferralRisk(authentication, 10L, 50L, request);

        assertThat(result.getId()).isEqualTo(123L);
        assertThat(result.getAssessmentReference()).isEqualTo("RRA-EXISTING-1");
        verify(referralSubmissionRepository, never()).findById(any());
        verify(riskAssessmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should retrieve latest assessment by referral ID")
    void shouldGetLatestAssessment() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        ReferralRiskAssessmentEntity assessment = ReferralRiskAssessmentEntity.builder()
                .id(88L)
                .assessmentReference("RRA-LATEST")
                .companyId(10L)
                .referralId(50L)
                .riskScore(10)
                .riskCategory(RiskCategory.LOW)
                .build();

        when(riskAssessmentRepository.findFirstByCompanyIdAndReferralIdOrderByAssessedAtDesc(10L, 50L))
                .thenReturn(Optional.of(assessment));

        ReferralRiskAssessmentDto result = riskService.getLatestAssessment(authentication, 10L, 50L);

        assertThat(result.getId()).isEqualTo(88L);
        assertThat(result.getAssessmentReference()).isEqualTo("RRA-LATEST");
    }

    @Test
    @DisplayName("Should allow platform admin to update risk rule weight and severity")
    void shouldUpdateRiskRule() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);

        ReferralRiskRuleEntity existingRule = ReferralRiskRuleEntity.builder()
                .id(1L)
                .ruleCode("ATTR_CONFLICT_UNRESOLVED")
                .ruleName("Unresolved Conflict")
                .category(RiskRuleCategory.ATTRIBUTION_INTEGRITY)
                .weight(30)
                .severity(RiskSeverity.HIGH)
                .enabled(true)
                .ruleVersion(1)
                .build();

        when(riskRuleRepository.findById(1L)).thenReturn(Optional.of(existingRule));
        when(riskRuleRepository.save(any(ReferralRiskRuleEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UpdateRiskRuleRequest updateReq = UpdateRiskRuleRequest.builder()
                .weight(40)
                .severity(RiskSeverity.CRITICAL)
                .reason("Calibrated fraud weight based on quarterly review")
                .build();

        ReferralRiskRuleDto updated = riskService.updateRiskRule(authentication, 1L, updateReq);

        assertThat(updated.getWeight()).isEqualTo(40);
        assertThat(updated.getSeverity()).isEqualTo(RiskSeverity.CRITICAL);
        assertThat(updated.getRuleVersion()).isEqualTo(2);

        verify(auditService).recordEvent(
                eq(authentication),
                eq(ReferralAuditEventType.REFERRAL_RISK_RULE_UPDATED),
                eq("REFERRAL_RISK_RULE"),
                eq(1L),
                isNull(),
                isNull(),
                isNull(),
                eq(ReferralAuditOutcome.SUCCESS),
                anyString(),
                isNull(),
                anyMap(),
                eq("Calibrated fraud weight based on quarterly review"),
                isNull(),
                eq("ReferralRiskAssessmentService"),
                anyMap()
        );
    }

    @Test
    @DisplayName("Tenant Isolation: Should throw ReferralNotFoundException for non-existent referral or cross-tenant query")
    void shouldRejectCrossTenantOrNonExistentReferral() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> riskService.assessReferralRisk(authentication, 10L, 999L, null))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessageContaining("not found for company #10");
    }
}

