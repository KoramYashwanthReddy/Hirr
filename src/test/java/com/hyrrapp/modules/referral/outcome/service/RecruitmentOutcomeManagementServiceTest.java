package com.hyrrapp.modules.referral.outcome.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.hiring.entity.ReferralJoiningConfirmationEntity;
import com.hyrrapp.modules.referral.hiring.model.JoiningConfirmationStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralJoiningConfirmationRepository;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.outcome.dto.*;
import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.entity.ReferralRecruitmentOutcomeEntity;
import com.hyrrapp.modules.referral.outcome.model.*;
import com.hyrrapp.modules.referral.outcome.repository.ReferralEarlyTerminationRepository;
import com.hyrrapp.modules.referral.outcome.repository.ReferralRecruitmentOutcomeRepository;
import com.hyrrapp.modules.referral.outcome.service.impl.RecruitmentOutcomeManagementServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 35: Recruitment Outcome Management Service Test Suite")
class RecruitmentOutcomeManagementServiceTest {

    @Mock
    private ReferralRecruitmentOutcomeRepository outcomeRepository;
    @Mock
    private ReferralEarlyTerminationRepository earlyTerminationRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private JobOfferRepository jobOfferRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private ReferralJoiningConfirmationRepository joiningConfirmationRepository;
    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;
    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;
    @Mock
    private ReferralOutcomeEligibilityCoordinator outcomeCoordinator;
    @Mock
    private TransactionalOutboxService outboxService;

    private ObjectMapper objectMapper;
    private RecruitmentOutcomeManagementServiceImpl service;

    private UserPrincipal recruiterPrincipal;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new RecruitmentOutcomeManagementServiceImpl(
                outcomeRepository,
                earlyTerminationRepository,
                jobApplicationRepository,
                jobOfferRepository,
                interviewRepository,
                joiningConfirmationRepository,
                linkageRepository,
                applicationLifecycleEngine,
                outcomeCoordinator,
                outboxService,
                objectMapper
        );

        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        candidatePrincipal = UserPrincipal.builder()
                .id(200L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
    }

    @Test
    @DisplayName("rejectApplication: Valid rejection records outcome, coordinates lifecycle, and publishes event")
    void testRejectApplication_Success() {
        Long appId = 101L;
        JobApplication application = new JobApplication();
        application.setId(appId);
        application.setCompanyId(5L);
        application.setUserId(200L);
        application.setStatus(ApplicationStatus.SCREENING);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .referralSubmissionId(10L)
                .jobApplicationId(appId)
                .isAuthoritative(true)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(appId)).thenReturn(Optional.of(linkage));
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> {
            ReferralRecruitmentOutcomeEntity entity = invocation.getArgument(0);
            entity.setId(1L);
            return entity;
        });
        when(outcomeCoordinator.coordinateOutcomeImpact(any(), any())).thenReturn(ReferralPolicyImpact.TERMINATED);

        RejectApplicationOutcomeRequest request = RejectApplicationOutcomeRequest.builder()
                .reasonCategory(OutcomeReasonCategory.SKILL_EXPERIENCE_MISALIGNMENT)
                .rejectionReason("Insufficient senior distributed systems experience")
                .idempotencyKey("REJ-101-1")
                .build();

        RecruitmentOutcomeDto result = service.rejectApplication(appId, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals(OutcomeCategory.RECRUITER_REJECTED, result.getOutcomeCategory());
        assertEquals(OutcomeReasonCategory.SKILL_EXPERIENCE_MISALIGNMENT, result.getReasonCategory());
        assertEquals(ReferralPolicyImpact.TERMINATED, result.getReferralImpactStatus());
        verify(outcomeRepository).save(any(ReferralRecruitmentOutcomeEntity.class));
        verify(outcomeCoordinator).coordinateOutcomeImpact(any(), eq(recruiterPrincipal));
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("rejectApplication: Throws ReferralValidationException when applicationId is null")
    void testRejectApplication_NullAppId() {
        assertThrows(ReferralValidationException.class, () ->
                service.rejectApplication(null, RejectApplicationOutcomeRequest.builder().build(), recruiterPrincipal));
    }

    @Test
    @DisplayName("rejectApplication: Throws ReferralNotFoundException when application does not exist")
    void testRejectApplication_NotFound() {
        when(jobApplicationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ReferralNotFoundException.class, () ->
                service.rejectApplication(999L, RejectApplicationOutcomeRequest.builder().build(), recruiterPrincipal));
    }

    @Test
    @DisplayName("withdrawApplication: Voluntary candidate withdrawal records outcome and transitions referral lifecycle")
    void testWithdrawApplication_Success() {
        Long appId = 101L;
        JobApplication application = new JobApplication();
        application.setId(appId);
        application.setCompanyId(5L);
        application.setUserId(200L);
        application.setStatus(ApplicationStatus.INTERVIEW);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .referralSubmissionId(10L)
                .jobApplicationId(appId)
                .isAuthoritative(true)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(appId)).thenReturn(Optional.of(linkage));
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> {
            ReferralRecruitmentOutcomeEntity entity = invocation.getArgument(0);
            entity.setId(2L);
            return entity;
        });
        when(outcomeCoordinator.coordinateOutcomeImpact(any(), any())).thenReturn(ReferralPolicyImpact.TERMINATED);

        WithdrawApplicationOutcomeRequest request = WithdrawApplicationOutcomeRequest.builder()
                .reasonCategory(OutcomeReasonCategory.ACCEPTED_ANOTHER_OFFER)
                .withdrawalReason("Accepted competitive offer at another company")
                .idempotencyKey("WITHDRAW-101-1")
                .build();

        RecruitmentOutcomeDto result = service.withdrawApplication(appId, request, candidatePrincipal);

        assertNotNull(result);
        assertEquals(2L, result.getId());
        assertEquals(OutcomeCategory.CANDIDATE_WITHDREW, result.getOutcomeCategory());
        assertEquals(OutcomeReasonCategory.ACCEPTED_ANOTHER_OFFER, result.getReasonCategory());
        verify(outcomeCoordinator).coordinateOutcomeImpact(any(), eq(candidatePrincipal));
    }

    @Test
    @DisplayName("cancelInterview: Cancels interview outcome and preserves overall referral lifecycle")
    void testCancelInterview_PreservesReferral() {
        Long appId = 101L;
        Long interviewId = 50L;
        JobApplication application = new JobApplication();
        application.setId(appId);
        application.setCompanyId(5L);

        Interview interview = new Interview();
        interview.setId(interviewId);
        interview.setApplicationId(appId);
        interview.setStatus(InterviewStatus.SCHEDULED);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .referralSubmissionId(10L)
                .jobApplicationId(appId)
                .isAuthoritative(true)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));
        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(appId)).thenReturn(Optional.of(linkage));
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> {
            ReferralRecruitmentOutcomeEntity entity = invocation.getArgument(0);
            entity.setId(3L);
            return entity;
        });
        when(outcomeCoordinator.coordinateOutcomeImpact(any(), any())).thenReturn(ReferralPolicyImpact.PRESERVED);

        CancelInterviewOutcomeRequest request = CancelInterviewOutcomeRequest.builder()
                .interviewId(interviewId)
                .reasonCategory(OutcomeReasonCategory.POSITION_CLOSED_OR_CANCELLED)
                .cancellationReason("Interviewer became unavailable, rescheduled next week")
                .idempotencyKey("CANCEL-INT-50")
                .build();

        RecruitmentOutcomeDto result = service.cancelInterview(appId, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(OutcomeCategory.INTERVIEW_CANCELLED, result.getOutcomeCategory());
        assertEquals(ReferralPolicyImpact.PRESERVED, result.getReferralImpactStatus());
        assertEquals(InterviewStatus.CANCELLED, interview.getStatus());
        verify(interviewRepository).save(interview);
    }

    @Test
    @DisplayName("recordInterviewNoShow: Flags interview milestone as REQUIRES_REVIEW")
    void testRecordInterviewNoShow_RequiresReview() {
        Long appId = 101L;
        Long interviewId = 50L;
        JobApplication application = new JobApplication();
        application.setId(appId);
        application.setCompanyId(5L);

        Interview interview = new Interview();
        interview.setId(interviewId);
        interview.setApplicationId(appId);
        interview.setStatus(InterviewStatus.SCHEDULED);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .referralSubmissionId(10L)
                .jobApplicationId(appId)
                .isAuthoritative(true)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));
        when(interviewRepository.findById(interviewId)).thenReturn(Optional.of(interview));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(appId)).thenReturn(Optional.of(linkage));
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> {
            ReferralRecruitmentOutcomeEntity entity = invocation.getArgument(0);
            entity.setId(4L);
            return entity;
        });
        when(outcomeCoordinator.coordinateOutcomeImpact(any(), any())).thenReturn(ReferralPolicyImpact.REQUIRES_REVIEW);

        RecordInterviewNoShowRequest request = RecordInterviewNoShowRequest.builder()
                .interviewId(interviewId)
                .notes("Candidate failed to connect to conference link")
                .idempotencyKey("NOSHOW-INT-50")
                .build();

        RecruitmentOutcomeDto result = service.recordInterviewNoShow(appId, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(OutcomeCategory.INTERVIEW_NO_SHOW, result.getOutcomeCategory());
        assertEquals(ReferralPolicyImpact.REQUIRES_REVIEW, result.getReferralImpactStatus());
    }

    @Test
    @DisplayName("withdrawOffer: Records offer withdrawal and revokes offer-accepted milestone reward")
    void testWithdrawOffer_Success() {
        Long appId = 101L;
        Long offerId = 75L;
        JobApplication application = new JobApplication();
        application.setId(appId);
        application.setCompanyId(5L);

        JobOffer offer = new JobOffer();
        offer.setId(offerId);
        offer.setApplicationId(appId);
        offer.setStatus(OfferStatus.EXTENDED);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .referralSubmissionId(10L)
                .jobApplicationId(appId)
                .isAuthoritative(true)
                .build();

        when(jobApplicationRepository.findById(appId)).thenReturn(Optional.of(application));
        when(jobOfferRepository.findById(offerId)).thenReturn(Optional.of(offer));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(appId)).thenReturn(Optional.of(linkage));
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> {
            ReferralRecruitmentOutcomeEntity entity = invocation.getArgument(0);
            entity.setId(5L);
            return entity;
        });
        when(outcomeCoordinator.coordinateOutcomeImpact(any(), any())).thenReturn(ReferralPolicyImpact.REWARD_REVOKED);

        WithdrawOfferOutcomeRequest request = WithdrawOfferOutcomeRequest.builder()
                .offerId(offerId)
                .reasonCategory(OutcomeReasonCategory.FAILED_PRE_HIRE_VERIFICATION)
                .withdrawalReason("Background verification discrepancies discovered")
                .idempotencyKey("WITHDRAW-OFFER-75")
                .build();

        RecruitmentOutcomeDto result = service.withdrawOffer(appId, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(OutcomeCategory.OFFER_WITHDRAWN, result.getOutcomeCategory());
        assertEquals(ReferralPolicyImpact.REWARD_REVOKED, result.getReferralImpactStatus());
        assertEquals(OfferStatus.WITHDRAWN, offer.getStatus());
        verify(jobOfferRepository).save(offer);
    }

    @Test
    @DisplayName("recordEarlyTermination: Early departure within retention window flags review without financial clawback")
    void testRecordEarlyTermination_BeforeRetention_RequiresReview() {
        Long joiningId = 10L;
        ReferralJoiningConfirmationEntity joining = ReferralJoiningConfirmationEntity.builder()
                .id(joiningId)
                .jobApplicationId(101L)
                .referralSubmissionId(5L)
                .companyId(50L)
                .candidateUserId(200L)
                .actualJoiningDate(LocalDate.now().minusDays(30))
                .status(JoiningConfirmationStatus.CONFIRMED)
                .build();

        when(joiningConfirmationRepository.findById(joiningId)).thenReturn(Optional.of(joining));
        when(earlyTerminationRepository.save(any(ReferralEarlyTerminationEntity.class))).thenAnswer(invocation -> {
            ReferralEarlyTerminationEntity entity = invocation.getArgument(0);
            entity.setId(1L);
            return entity;
        });
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(outcomeCoordinator.coordinateEarlyTerminationImpact(any(), any())).thenReturn(ReferralPolicyImpact.RETENTION_FAILED_REVIEW_REQUESTED);

        RecordEarlyTerminationRequest request = RecordEarlyTerminationRequest.builder()
                .joiningConfirmationId(joiningId)
                .terminationDate(LocalDate.now())
                .terminationReasonCategory("EARLY_RESIGNATION")
                .terminationDetails("Employee resigned after 30 days due to personal relocation")
                .idempotencyKey("EARLY-TERM-10")
                .build();

        EarlyTerminationDto result = service.recordEarlyTermination(request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals(30, result.getDaysEmployed());
        assertEquals(90, result.getRequiredRetentionDays());
        assertFalse(result.getRetentionPeriodMet());
        assertEquals(OutcomeVerificationStatus.REQUIRES_REVIEW, result.getVerificationStatus());
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("recordEarlyTermination: Departure after retention threshold fulfills policy requirement")
    void testRecordEarlyTermination_AfterRetention_RetentionMet() {
        Long joiningId = 10L;
        ReferralJoiningConfirmationEntity joining = ReferralJoiningConfirmationEntity.builder()
                .id(joiningId)
                .jobApplicationId(101L)
                .referralSubmissionId(5L)
                .companyId(50L)
                .candidateUserId(200L)
                .actualJoiningDate(LocalDate.now().minusDays(100))
                .status(JoiningConfirmationStatus.CONFIRMED)
                .build();

        when(joiningConfirmationRepository.findById(joiningId)).thenReturn(Optional.of(joining));
        when(earlyTerminationRepository.save(any(ReferralEarlyTerminationEntity.class))).thenAnswer(invocation -> {
            ReferralEarlyTerminationEntity entity = invocation.getArgument(0);
            entity.setId(2L);
            return entity;
        });
        when(outcomeRepository.save(any(ReferralRecruitmentOutcomeEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(outcomeCoordinator.coordinateEarlyTerminationImpact(any(), any())).thenReturn(ReferralPolicyImpact.RETENTION_MET);

        RecordEarlyTerminationRequest request = RecordEarlyTerminationRequest.builder()
                .joiningConfirmationId(joiningId)
                .terminationDate(LocalDate.now())
                .terminationReasonCategory("EARLY_RESIGNATION")
                .terminationDetails("Completed 100 days prior to departure")
                .idempotencyKey("EARLY-TERM-100")
                .build();

        EarlyTerminationDto result = service.recordEarlyTermination(request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(100, result.getDaysEmployed());
        assertTrue(result.getRetentionPeriodMet());
        assertEquals(OutcomeVerificationStatus.VERIFIED, result.getVerificationStatus());
    }

    @Test
    @DisplayName("resolveEarlyTermination: Admin resolution completes review")
    void testResolveEarlyTermination_AdminDecision() {
        Long termId = 1L;
        ReferralEarlyTerminationEntity earlyTerm = ReferralEarlyTerminationEntity.builder()
                .id(termId)
                .companyId(50L)
                .joiningConfirmationId(10L)
                .referralSubmissionId(5L)
                .jobApplicationId(101L)
                .daysEmployed(45)
                .requiredRetentionDays(90)
                .retentionPeriodMet(false)
                .verificationStatus(OutcomeVerificationStatus.REQUIRES_REVIEW)
                .build();

        when(earlyTerminationRepository.findById(termId)).thenReturn(Optional.of(earlyTerm));
        when(earlyTerminationRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResolveEarlyTerminationRequest request = ResolveEarlyTerminationRequest.builder()
                .decision(OutcomeVerificationStatus.RESOLVED)
                .reviewNotes("Admin approved retention waiver due to company department reorganization")
                .build();

        EarlyTerminationDto result = service.resolveEarlyTermination(termId, request, adminPrincipal);

        assertNotNull(result);
        assertEquals(OutcomeVerificationStatus.RESOLVED, result.getVerificationStatus());
        assertNotNull(result.getReviewedAt());
    }

    @Test
    @DisplayName("getPolicyExplanation: Returns structured checklist explaining policy impact")
    void testGetPolicyExplanation_Success() {
        Long outcomeId = 1L;
        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .id(outcomeId)
                .referralSubmissionId(10L)
                .jobApplicationId(101L)
                .companyId(5L)
                .targetEntityType(OutcomeTargetEntityType.APPLICATION)
                .targetEntityId(101L)
                .previousState("IN_REVIEW")
                .resultingState("REJECTED")
                .outcomeCategory(OutcomeCategory.RECRUITER_REJECTED)
                .referralImpactStatus(ReferralPolicyImpact.TERMINATED)
                .reasonCategory(OutcomeReasonCategory.SKILL_EXPERIENCE_MISALIGNMENT)
                .reasonDetails("Candidate not selected")
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .build();

        when(outcomeRepository.findById(outcomeId)).thenReturn(Optional.of(outcome));

        ReferralOutcomePolicyExplanationDto explanation = service.getPolicyExplanation(outcomeId, recruiterPrincipal);

        assertNotNull(explanation);
        assertEquals(outcomeId, explanation.getOutcomeId());
        assertEquals(OutcomeCategory.RECRUITER_REJECTED, explanation.getOutcomeCategory());
        assertEquals(ReferralPolicyImpact.TERMINATED, explanation.getPolicyImpact());
        assertFalse(explanation.getChecklist().isEmpty());
    }
}

