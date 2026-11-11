package com.hyrrapp.modules.referral.interviewreward.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.interviewreward.dto.*;
import com.hyrrapp.modules.referral.interviewreward.entity.ReferralInterviewRewardEligibilityEntity;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import com.hyrrapp.modules.referral.interviewreward.repository.ReferralInterviewRewardEligibilityRepository;
import com.hyrrapp.modules.referral.interviewreward.service.impl.InterviewMicroRewardEligibilityServiceImpl;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 33: Interview Micro-Reward Eligibility Service Test Suite")
class InterviewMicroRewardEligibilityServiceTest {

    @Mock
    private ReferralInterviewRewardEligibilityRepository eligibilityRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;
    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;
    @Mock
    private ReferralBountyRuleRepository bountyRuleRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TransactionalOutboxService outboxService;

    private ObjectMapper objectMapper;
    private InterviewMicroRewardEligibilityServiceImpl service;

    private UserPrincipal adminPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal referrerPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new InterviewMicroRewardEligibilityServiceImpl(
                eligibilityRepository,
                interviewRepository,
                jobApplicationRepository,
                linkageRepository,
                referralSubmissionRepository,
                bountyRuleRepository,
                userRepository,
                outboxService,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@tenant.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("recruiter@tenant.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        referrerPrincipal = UserPrincipal.builder()
                .id(300L)
                .email("referrer@domain.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_REFERRER")))
                .build();
    }

    private Interview createMockInterview(Long interviewId, Long applicationId, Long companyId, InterviewStatus status) {
        JobApplication application = JobApplication.builder()
                .id(applicationId)
                .companyId(companyId)
                .userId(100L)
                .jobId(200L)
                .build();

        return Interview.builder()
                .id(interviewId)
                .application(application)
                .companyId(companyId)
                .status(status)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build();
    }

    private ReferralApplicationLinkageEntity createMockLinkage(Long applicationId, Long referralSubmissionId, Long companyId) {
        return ReferralApplicationLinkageEntity.builder()
                .id(10L)
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .companyId(companyId)
                .isAuthoritative(true)
                .build();
    }

    private ReferralSubmissionEntity createMockSubmission(Long submissionId, Long companyId, Long referrerId, Long candidateId, ReferralLifecycleState state) {
        return ReferralSubmissionEntity.builder()
                .id(submissionId)
                .companyId(companyId)
                .campaignId(500L)
                .jobId(200L)
                .referrerUserId(referrerId)
                .candidateUserId(candidateId)
                .candidateEmail("candidate@domain.com")
                .lifecycleStatus(state)
                .build();
    }

    private ReferralBountyRuleEntity createMockRule(Long ruleId, Long companyId, BigDecimal amount, String conditionsJson) {
        return ReferralBountyRuleEntity.builder()
                .id(ruleId)
                .companyId(companyId)
                .bountyAmount(amount)
                .currency("USD")
                .conditionsJson(conditionsJson)
                .status(BountyRuleStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("1. Successfully evaluates qualifying scheduled interview to ELIGIBLE")
    void testEvaluateScheduledInterview_Eligible() {
        Long interviewId = 101L;
        Long applicationId = 50L;
        Long companyId = 1L;
        Long submissionId = 10L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 300L, 100L, ReferralLifecycleState.IN_RECRUITMENT);
        ReferralBountyRuleEntity rule = createMockRule(1L, companyId, new BigDecimal("50.00"), "{}");

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(eligibilityRepository.findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(submissionId, interviewId, InterviewRewardMilestone.INTERVIEW_SCHEDULED))
                .thenReturn(Optional.empty());
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));
        when(bountyRuleRepository.findCandidateRulesForEvaluation(eq(companyId), any(), any(), any())).thenReturn(List.of(rule));
        when(eligibilityRepository.countByReferralSubmissionIdAndStatus(submissionId, InterviewRewardEligibilityStatus.ELIGIBLE)).thenReturn(0L);

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> {
                    ReferralInterviewRewardEligibilityEntity entity = inv.getArgument(0);
                    entity.setId(999L);
                    return entity;
                });

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-1",
                "corr-1",
                "idem-1"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.ELIGIBLE, result.getStatus());
        assertEquals(new BigDecimal("50.00"), result.getRewardAmount());
        assertEquals(InterviewRewardMilestone.INTERVIEW_SCHEDULED, result.getQualifyingMilestone());
        verify(outboxService, times(1)).recordEnvelope(any());
    }

    @Test
    @DisplayName("2. Successfully evaluates qualifying completed interview to ELIGIBLE")
    void testEvaluateCompletedInterview_Eligible() {
        Long interviewId = 102L;
        Long applicationId = 50L;
        Long companyId = 1L;
        Long submissionId = 10L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.COMPLETED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 300L, 100L, ReferralLifecycleState.IN_RECRUITMENT);
        ReferralBountyRuleEntity rule = createMockRule(2L, companyId, new BigDecimal("100.00"), "{}");

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(eligibilityRepository.findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(submissionId, interviewId, InterviewRewardMilestone.INTERVIEW_COMPLETED))
                .thenReturn(Optional.empty());
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));
        when(bountyRuleRepository.findCandidateRulesForEvaluation(eq(companyId), any(), any(), any())).thenReturn(List.of(rule));
        when(eligibilityRepository.countByReferralSubmissionIdAndStatus(submissionId, InterviewRewardEligibilityStatus.ELIGIBLE)).thenReturn(0L);

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> {
                    ReferralInterviewRewardEligibilityEntity entity = inv.getArgument(0);
                    entity.setId(1000L);
                    return entity;
                });

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_COMPLETED,
                "evt-2",
                "corr-2",
                "idem-2"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.ELIGIBLE, result.getStatus());
        assertEquals(new BigDecimal("100.00"), result.getRewardAmount());
        assertEquals(InterviewRewardMilestone.INTERVIEW_COMPLETED, result.getQualifyingMilestone());
    }

    @Test
    @DisplayName("3. Scheduled interview alone does not satisfy completed milestone requirement")
    void testEvaluateScheduledInterviewForCompletedMilestone_Ineligible() {
        Long interviewId = 103L;
        Long applicationId = 50L;
        Long companyId = 1L;
        Long submissionId = 10L;

        // Interview is only SCHEDULED
        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 300L, 100L, ReferralLifecycleState.IN_RECRUITMENT);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(eligibilityRepository.findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(submissionId, interviewId, InterviewRewardMilestone.INTERVIEW_COMPLETED))
                .thenReturn(Optional.empty());
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_COMPLETED,
                "evt-3",
                "corr-3",
                "idem-3"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.INELIGIBLE, result.getStatus());
        assertTrue(result.getDecisionReason().contains("Scheduled interview alone"));
        assertEquals(BigDecimal.ZERO, result.getRewardAmount());
    }

    @Test
    @DisplayName("4. Unreferred application returns null without creating reward eligibility")
    void testUnreferredApplication_ReturnsNull() {
        Long interviewId = 104L;
        Long applicationId = 51L;
        Long companyId = 1L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.empty());

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-4",
                "corr-4",
                "idem-4"
        );

        assertNull(result);
        verify(eligibilityRepository, never()).save(any());
    }

    @Test
    @DisplayName("5. Missing active bounty rule marks eligibility as INELIGIBLE")
    void testMissingBountyRule_Ineligible() {
        Long interviewId = 105L;
        Long applicationId = 52L;
        Long companyId = 1L;
        Long submissionId = 12L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 300L, 100L, ReferralLifecycleState.IN_RECRUITMENT);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));
        when(bountyRuleRepository.findCandidateRulesForEvaluation(eq(companyId), any(), any(), any())).thenReturn(Collections.emptyList());

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-5",
                "corr-5",
                "idem-5"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.INELIGIBLE, result.getStatus());
        assertTrue(result.getDecisionReason().contains("No active bounty rule configured"));
    }

    @Test
    @DisplayName("6. Self-referral detection prevents reward eligibility")
    void testSelfReferral_Ineligible() {
        Long interviewId = 106L;
        Long applicationId = 53L;
        Long companyId = 1L;
        Long submissionId = 13L;

        // Referrer user ID matches candidate applicant user ID (100L)
        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 100L, 100L, ReferralLifecycleState.IN_RECRUITMENT);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-6",
                "corr-6",
                "idem-6"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.INELIGIBLE, result.getStatus());
        assertTrue(result.getDecisionReason().contains("Self-referral policy violation"));
    }

    @Test
    @DisplayName("7. Active fraud review flag routes eligibility to REQUIRES_REVIEW")
    void testActiveFraudReview_RequiresReview() {
        Long interviewId = 107L;
        Long applicationId = 54L;
        Long companyId = 1L;
        Long submissionId = 14L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        // Lifecycle status is REQUIRES_REVIEW
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 300L, 100L, ReferralLifecycleState.REQUIRES_REVIEW);

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-7",
                "corr-7",
                "idem-7"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.REQUIRES_REVIEW, result.getStatus());
        assertTrue(result.getDecisionReason().contains("flagged for fraud review"));
    }

    @Test
    @DisplayName("8. Per-referral interview reward cap enforces single reward limit")
    void testPerReferralCap_Ineligible() {
        Long interviewId = 108L;
        Long applicationId = 55L;
        Long companyId = 1L;
        Long submissionId = 15L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralSubmissionEntity submission = createMockSubmission(submissionId, companyId, 300L, 100L, ReferralLifecycleState.IN_RECRUITMENT);
        ReferralBountyRuleEntity rule = createMockRule(5L, companyId, new BigDecimal("50.00"), "{}");

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));
        when(bountyRuleRepository.findCandidateRulesForEvaluation(eq(companyId), any(), any(), any())).thenReturn(List.of(rule));
        // Already has 1 ELIGIBLE reward for this referral
        when(eligibilityRepository.countByReferralSubmissionIdAndStatus(submissionId, InterviewRewardEligibilityStatus.ELIGIBLE)).thenReturn(1L);

        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-8",
                "corr-8",
                "idem-8"
        );

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.INELIGIBLE, result.getStatus());
        assertTrue(result.getDecisionReason().contains("Maximum qualifying interview"));
    }

    @Test
    @DisplayName("9. Duplicate event idempotency returns existing record")
    void testDuplicateEvent_Idempotency() {
        Long interviewId = 109L;
        Long applicationId = 56L;
        Long companyId = 1L;
        Long submissionId = 16L;

        Interview interview = createMockInterview(interviewId, applicationId, companyId, InterviewStatus.SCHEDULED);
        ReferralApplicationLinkageEntity linkage = createMockLinkage(applicationId, submissionId, companyId);
        ReferralInterviewRewardEligibilityEntity existing = ReferralInterviewRewardEligibilityEntity.builder()
                .id(888L)
                .interviewId(interviewId)
                .referralSubmissionId(submissionId)
                .qualifyingMilestone(InterviewRewardMilestone.INTERVIEW_SCHEDULED)
                .status(InterviewRewardEligibilityStatus.ELIGIBLE)
                .rewardAmount(new BigDecimal("50.00"))
                .currency("USD")
                .build();

        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(interview.getApplication()));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(eligibilityRepository.findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(submissionId, interviewId, InterviewRewardMilestone.INTERVIEW_SCHEDULED))
                .thenReturn(Optional.of(existing));

        InterviewRewardEligibilityDto result = service.evaluateInterviewMilestone(
                interviewId,
                InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                "evt-9",
                "corr-9",
                "idem-9"
        );

        assertNotNull(result);
        assertEquals(888L, result.getId());
        assertEquals(InterviewRewardEligibilityStatus.ELIGIBLE, result.getStatus());
        verify(eligibilityRepository, never()).save(any());
    }

    @Test
    @DisplayName("10. Admin resolution of pending review: APPROVE to ELIGIBLE")
    void testResolvePendingEligibility_Approve() {
        Long eligibilityId = 500L;
        ReferralInterviewRewardEligibilityEntity entity = ReferralInterviewRewardEligibilityEntity.builder()
                .id(eligibilityId)
                .status(InterviewRewardEligibilityStatus.REQUIRES_REVIEW)
                .qualifyingMilestone(InterviewRewardMilestone.INTERVIEW_SCHEDULED)
                .rewardAmount(new BigDecimal("50.00"))
                .currency("USD")
                .companyId(1L)
                .build();

        when(eligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(entity));
        when(eligibilityRepository.save(any(ReferralInterviewRewardEligibilityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ResolveInterviewRewardRequest request = ResolveInterviewRewardRequest.builder()
                .decision("APPROVE")
                .resolutionNotes("Manual review verified interview attendance")
                .build();

        InterviewRewardEligibilityDto result = service.resolvePendingEligibility(eligibilityId, request, adminPrincipal);

        assertNotNull(result);
        assertEquals(InterviewRewardEligibilityStatus.ELIGIBLE, result.getStatus());
        assertTrue(result.getDecisionReason().contains("Manual review verified interview attendance"));
        assertEquals(1L, result.getReviewedByUserId());
        assertNotNull(result.getReviewedAt());
        verify(outboxService, times(1)).recordEnvelope(any());
    }

    @Test
    @DisplayName("11. Decision explanation checklist is structured and informative")
    void testGetDecisionExplanation() {
        Long eligibilityId = 600L;
        ReferralInterviewRewardEligibilityEntity entity = ReferralInterviewRewardEligibilityEntity.builder()
                .id(eligibilityId)
                .interviewId(110L)
                .referralSubmissionId(20L)
                .ruleId(1L)
                .ruleVersion(1)
                .qualifyingMilestone(InterviewRewardMilestone.INTERVIEW_SCHEDULED)
                .status(InterviewRewardEligibilityStatus.ELIGIBLE)
                .rewardAmount(new BigDecimal("50.00"))
                .currency("USD")
                .decisionReason("All qualifying criteria passed")
                .createdAt(LocalDateTime.now())
                .companyId(1L)
                .build();

        when(eligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(entity));

        InterviewRewardDecisionExplanationDto explanation = service.getDecisionExplanation(eligibilityId, adminPrincipal);

        assertNotNull(explanation);
        assertEquals(eligibilityId, explanation.getEligibilityId());
        assertEquals(InterviewRewardEligibilityStatus.ELIGIBLE, explanation.getStatus());
        assertNotNull(explanation.getChecklist());
        assertTrue(explanation.getChecklist().size() >= 4);
        assertTrue(explanation.getChecklist().stream().allMatch(InterviewRewardDecisionExplanationDto.ExplanationChecklistItem::isPassed));
    }
}
