package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralBountyEvaluationEntity;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleVersionEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralBountyEvaluationRepository;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleVersionRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralBountyRuleServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralBountyRuleServiceTest {

    @Mock
    private ReferralBountyRuleRepository bountyRuleRepository;

    @Mock
    private ReferralBountyRuleVersionRepository bountyRuleVersionRepository;

    @Mock
    private ReferralBountyEvaluationRepository bountyEvaluationRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralAuditService auditService;

    private ReferralBountyRuleServiceImpl bountyRuleService;

    private Authentication recruiterAuth;
    private ReferralCampaignEntity testCampaign;
    private JobPosting testJob;

    @BeforeEach
    void setUp() {
        bountyRuleService = new ReferralBountyRuleServiceImpl(
                bountyRuleRepository,
                bountyRuleVersionRepository,
                bountyEvaluationRepository,
                campaignRepository,
                jobPostingRepository,
                tenantIsolationService,
                authorizationService,
                auditService
        );

        UserPrincipal recruiter = new UserPrincipal(
                10L, "recruiter@acme.com", "secret", "Alice", "Recruiter",
                Role.RECRUITER, true,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
        recruiterAuth = new UsernamePasswordAuthenticationToken(recruiter, null, recruiter.getAuthorities());

        testCampaign = ReferralCampaignEntity.builder()
                .id(100L)
                .companyId(101L)
                .campaignCode("CAMP-100")
                .name("Engineering Referral Blitz")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("2000.00"))
                .maxBountyCap(new BigDecimal("5000.00"))
                .build();

        testJob = JobPosting.builder()
                .id(501L)
                .companyId(101L)
                .title("Senior Distributed Systems Engineer")
                .status("ACTIVE")
                .build();

        TenantContextDescriptor tenantDescriptor = TenantContextDescriptor.builder()
                .tenantId(101L)
                .build();
        lenient().when(tenantIsolationService.resolveTrustedTenantContext(any(), any())).thenReturn(tenantDescriptor);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("createRule: creates bounty rule in DRAFT status with valid monetary parameters")
    void shouldCreateBountyRuleSuccessfully() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(testCampaign));
        when(bountyRuleRepository.save(any(ReferralBountyRuleEntity.class))).thenAnswer(invocation -> {
            ReferralBountyRuleEntity entity = invocation.getArgument(0);
            entity.setId(1L);
            return entity;
        });

        CreateBountyRuleRequest request = CreateBountyRuleRequest.builder()
                .ruleName("Standard Tech Hire Bounty")
                .bountyAmount(new BigDecimal("2500.00"))
                .currency("USD")
                .rewardType(BountyRewardType.FIXED_AMOUNT)
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .probationDays(90)
                .rulePriority(10)
                .build();

        ReferralBountyRuleDto result = bountyRuleService.createRule(recruiterAuth, 101L, 100L, request);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getStatus()).isEqualTo(BountyRuleStatus.DRAFT);
        assertThat(result.getBountyAmount()).isEqualByComparingTo("2500.00");
        assertThat(result.getCurrency()).isEqualTo("USD");
        assertThat(result.getCreditRewardQuantity()).isEqualByComparingTo("2500.00");
        assertThat(result.getRewardUnitType()).isEqualTo(com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS);
        assertThat(result.getRuleVersion()).isEqualTo(1);
        verify(bountyRuleRepository).save(any(ReferralBountyRuleEntity.class));
        verify(auditService).recordEvent(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("createRule: rejects negative bounty amount")
    void shouldRejectNegativeBountyAmount() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(testCampaign));

        CreateBountyRuleRequest request = CreateBountyRuleRequest.builder()
                .ruleName("Invalid Negative Bounty")
                .bountyAmount(new BigDecimal("-100.00"))
                .currency("USD")
                .build();

        assertThrows(ReferralValidationException.class, () ->
                bountyRuleService.createRule(recruiterAuth, 101L, 100L, request));
    }

    @Test
    @DisplayName("createRule: rejects invalid ISO-4217 currency code")
    void shouldRejectInvalidCurrencyCode() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(testCampaign));

        CreateBountyRuleRequest request = CreateBountyRuleRequest.builder()
                .ruleName("Invalid Currency")
                .bountyAmount(new BigDecimal("1000.00"))
                .currency("ZZZ")
                .build();

        assertThrows(ReferralValidationException.class, () ->
                bountyRuleService.createRule(recruiterAuth, 101L, 100L, request));
    }

    @Test
    @DisplayName("createRule: rejects bounty exceeding campaign max bounty cap")
    void shouldRejectBountyAmountExceedingCampaignCap() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(testCampaign));

        CreateBountyRuleRequest request = CreateBountyRuleRequest.builder()
                .ruleName("Excessive Bounty")
                .bountyAmount(new BigDecimal("6000.00")) // Exceeds 5000.00 cap
                .currency("USD")
                .build();

        assertThrows(ReferralValidationException.class, () ->
                bountyRuleService.createRule(recruiterAuth, 101L, 100L, request));
    }

    @Test
    @DisplayName("updateRule: DRAFT rule is updated in-place without version snapshot")
    void shouldUpdateDraftRuleWithoutVersionSnapshot() {
        ReferralBountyRuleEntity draftRule = ReferralBountyRuleEntity.builder()
                .id(1L)
                .companyId(101L)
                .campaignId(100L)
                .ruleName("Draft Rule")
                .status(BountyRuleStatus.DRAFT)
                .bountyAmount(new BigDecimal("1500.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .ruleVersion(1)
                .build();

        when(bountyRuleRepository.findByIdAndCompanyId(1L, 101L)).thenReturn(Optional.of(draftRule));
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(testCampaign));
        when(bountyRuleRepository.save(any(ReferralBountyRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateBountyRuleRequest request = UpdateBountyRuleRequest.builder()
                .ruleName("Updated Draft Rule")
                .bountyAmount(new BigDecimal("1800.00"))
                .build();

        ReferralBountyRuleDto updated = bountyRuleService.updateRule(recruiterAuth, 101L, 1L, request);

        assertThat(updated.getRuleName()).isEqualTo("Updated Draft Rule");
        assertThat(updated.getBountyAmount()).isEqualByComparingTo("1800.00");
        assertThat(updated.getRuleVersion()).isEqualTo(1);
        verify(bountyRuleVersionRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateRule: ACTIVE rule triggers immutable version snapshot and increments ruleVersion")
    void shouldUpdateActiveRuleAndCreateVersionSnapshot() {
        ReferralBountyRuleEntity activeRule = ReferralBountyRuleEntity.builder()
                .id(1L)
                .companyId(101L)
                .campaignId(100L)
                .ruleName("Active Live Bounty")
                .status(BountyRuleStatus.ACTIVE)
                .bountyAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardType(BountyRewardType.FIXED_AMOUNT)
                .rulePriority(5)
                .probationDays(90)
                .ruleVersion(1)
                .build();

        when(bountyRuleRepository.findByIdAndCompanyId(1L, 101L)).thenReturn(Optional.of(activeRule));
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(testCampaign));
        when(bountyRuleRepository.save(any(ReferralBountyRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateBountyRuleRequest request = UpdateBountyRuleRequest.builder()
                .bountyAmount(new BigDecimal("2500.00"))
                .changeReason("Increased reward due to hiring surge")
                .build();

        ReferralBountyRuleDto updated = bountyRuleService.updateRule(recruiterAuth, 101L, 1L, request);

        assertThat(updated.getBountyAmount()).isEqualByComparingTo("2500.00");
        assertThat(updated.getRuleVersion()).isEqualTo(2); // Incremented
        verify(bountyRuleVersionRepository).save(any(ReferralBountyRuleVersionEntity.class));
    }

    @Test
    @DisplayName("activateRule: successfully activates rule when no conflicting active rule exists")
    void shouldActivateRuleSuccessfully() {
        ReferralBountyRuleEntity draftRule = ReferralBountyRuleEntity.builder()
                .id(1L)
                .companyId(101L)
                .campaignId(100L)
                .ruleName("Draft to Activate")
                .status(BountyRuleStatus.DRAFT)
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .jobId(null)
                .build();

        when(bountyRuleRepository.findByIdAndCompanyId(1L, 101L)).thenReturn(Optional.of(draftRule));
        when(bountyRuleRepository.findConflictingActiveRules(101L, 100L, null, RewardMilestone.CANDIDATE_HIRED, 1L))
                .thenReturn(List.of());
        when(bountyRuleRepository.save(any(ReferralBountyRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReferralBountyRuleDto activated = bountyRuleService.activateRule(recruiterAuth, 101L, 1L);

        assertThat(activated.getStatus()).isEqualTo(BountyRuleStatus.ACTIVE);
        verify(bountyRuleRepository).save(draftRule);
    }

    @Test
    @DisplayName("activateRule: rejects activation when conflicting active rule exists for same milestone and scope")
    void shouldRejectActivationWhenConflictingRuleExists() {
        ReferralBountyRuleEntity draftRule = ReferralBountyRuleEntity.builder()
                .id(2L)
                .companyId(101L)
                .campaignId(100L)
                .ruleName("Conflicting Rule")
                .status(BountyRuleStatus.DRAFT)
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .jobId(null)
                .build();

        ReferralBountyRuleEntity existingActiveRule = ReferralBountyRuleEntity.builder()
                .id(1L)
                .ruleName("Already Active Rule")
                .status(BountyRuleStatus.ACTIVE)
                .build();

        when(bountyRuleRepository.findByIdAndCompanyId(2L, 101L)).thenReturn(Optional.of(draftRule));
        when(bountyRuleRepository.findConflictingActiveRules(101L, 100L, null, RewardMilestone.CANDIDATE_HIRED, 2L))
                .thenReturn(List.of(existingActiveRule));

        assertThrows(ReferralValidationException.class, () ->
                bountyRuleService.activateRule(recruiterAuth, 101L, 2L));
    }

    @Test
    @DisplayName("deactivateRule and archiveRule: state transitions succeed")
    void shouldDeactivateAndArchiveRule() {
        ReferralBountyRuleEntity activeRule = ReferralBountyRuleEntity.builder()
                .id(1L)
                .companyId(101L)
                .campaignId(100L)
                .ruleName("Active Rule")
                .status(BountyRuleStatus.ACTIVE)
                .build();

        when(bountyRuleRepository.findByIdAndCompanyId(1L, 101L)).thenReturn(Optional.of(activeRule));
        when(bountyRuleRepository.save(any(ReferralBountyRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReferralBountyRuleDto deactivated = bountyRuleService.deactivateRule(recruiterAuth, 101L, 1L);
        assertThat(deactivated.getStatus()).isEqualTo(BountyRuleStatus.INACTIVE);

        ReferralBountyRuleDto archived = bountyRuleService.archiveRule(recruiterAuth, 101L, 1L);
        assertThat(archived.getStatus()).isEqualTo(BountyRuleStatus.ARCHIVED);

        // Cannot update archived rule
        UpdateBountyRuleRequest updateReq = UpdateBountyRuleRequest.builder().ruleName("New Name").build();
        assertThrows(ReferralDomainException.class, () ->
                bountyRuleService.updateRule(recruiterAuth, 101L, 1L, updateReq));
    }

    @Test
    @DisplayName("evaluateReferralReward: applies job-specific rule override over campaign default")
    void shouldEvaluateRewardWithJobSpecificPrecedence() {
        ReferralBountyRuleEntity campaignDefaultRule = ReferralBountyRuleEntity.builder()
                .id(1L)
                .companyId(101L)
                .campaignId(100L)
                .jobId(null) // default
                .ruleName("General Campaign Bounty")
                .bountyAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .ruleVersion(1)
                .build();

        ReferralBountyRuleEntity jobSpecificRule = ReferralBountyRuleEntity.builder()
                .id(2L)
                .companyId(101L)
                .campaignId(100L)
                .jobId(501L) // specific
                .ruleName("Senior Engineer Premium Bounty")
                .bountyAmount(new BigDecimal("3500.00"))
                .currency("USD")
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .ruleVersion(1)
                .build();

        // Repository returns candidate list ordered by precedence (job-specific first)
        when(bountyRuleRepository.findCandidateRulesForEvaluation(101L, 100L, 501L, RewardMilestone.CANDIDATE_HIRED))
                .thenReturn(List.of(jobSpecificRule, campaignDefaultRule));

        when(bountyEvaluationRepository.save(any(ReferralBountyEvaluationEntity.class))).thenAnswer(invocation -> {
            ReferralBountyEvaluationEntity entity = invocation.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        ReferralRewardEvaluationRequest request = ReferralRewardEvaluationRequest.builder()
                .referralId(5001L)
                .campaignId(100L)
                .jobId(501L)
                .milestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralRewardEvaluationResultDto result = bountyRuleService.evaluateReferralReward(recruiterAuth, 101L, request);

        assertThat(result.getOutcome()).isEqualTo(EligibilityEvaluationOutcome.ELIGIBLE);
        assertThat(result.getRuleId()).isEqualTo(2L); // Selected the job-specific rule!
        assertThat(result.getEvaluatedAmount()).isEqualByComparingTo("3500.00");
        assertThat(result.getReasonMessage()).contains("[Job-Specific Override]");
        verify(bountyEvaluationRepository).save(any(ReferralBountyEvaluationEntity.class));
    }

    @Test
    @DisplayName("evaluateReferralReward: returns NOT_ELIGIBLE when no active rule matches milestone")
    void shouldEvaluateNotEligibleWhenNoActiveRuleExists() {
        when(bountyRuleRepository.findCandidateRulesForEvaluation(101L, 100L, 501L, RewardMilestone.FIRST_INTERVIEW_COMPLETED))
                .thenReturn(List.of());

        when(bountyEvaluationRepository.save(any(ReferralBountyEvaluationEntity.class))).thenAnswer(invocation -> {
            ReferralBountyEvaluationEntity entity = invocation.getArgument(0);
            entity.setId(11L);
            return entity;
        });

        ReferralRewardEvaluationRequest request = ReferralRewardEvaluationRequest.builder()
                .referralId(5002L)
                .campaignId(100L)
                .jobId(501L)
                .milestone(RewardMilestone.FIRST_INTERVIEW_COMPLETED)
                .build();

        ReferralRewardEvaluationResultDto result = bountyRuleService.evaluateReferralReward(recruiterAuth, 101L, request);

        assertThat(result.getOutcome()).isEqualTo(EligibilityEvaluationOutcome.NOT_ELIGIBLE);
        assertThat(result.getEvaluatedAmount()).isEqualByComparingTo("0.00");
        assertThat(result.getReasonCode()).isEqualTo("NO_ACTIVE_RULE");
    }

    @Test
    @DisplayName("evaluateReferralReward: returns cached evaluation for matching idempotencyKey")
    void shouldReturnCachedEvaluationForIdempotencyKey() {
        ReferralBountyEvaluationEntity cached = ReferralBountyEvaluationEntity.builder()
                .id(99L)
                .referralId(5001L)
                .companyId(101L)
                .campaignId(100L)
                .evaluatedMilestone(RewardMilestone.CANDIDATE_HIRED)
                .evaluationOutcome(EligibilityEvaluationOutcome.ELIGIBLE)
                .evaluatedAmount(new BigDecimal("2500.00"))
                .currency("USD")
                .idempotencyKey("idem-eval-12345")
                .reasonCode("RULE_EVALUATED_ELIGIBLE")
                .evaluatedAt(LocalDateTime.now())
                .build();

        when(bountyEvaluationRepository.findByIdempotencyKeyAndCompanyId("idem-eval-12345", 101L))
                .thenReturn(Optional.of(cached));

        ReferralRewardEvaluationRequest request = ReferralRewardEvaluationRequest.builder()
                .referralId(5001L)
                .campaignId(100L)
                .milestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("idem-eval-12345")
                .build();

        ReferralRewardEvaluationResultDto result = bountyRuleService.evaluateReferralReward(recruiterAuth, 101L, request);

        assertThat(result.getEvaluationId()).isEqualTo(99L);
        assertThat(result.getOutcome()).isEqualTo(EligibilityEvaluationOutcome.ELIGIBLE);
        // Verify no re-evaluation or save
        verify(bountyEvaluationRepository, never()).save(any());
    }
}

