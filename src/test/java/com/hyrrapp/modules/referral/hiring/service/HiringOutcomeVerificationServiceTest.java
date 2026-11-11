package com.hyrrapp.modules.referral.hiring.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.hiring.dto.*;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringVerificationEntity;
import com.hyrrapp.modules.referral.hiring.entity.ReferralJoiningConfirmationEntity;
import com.hyrrapp.modules.referral.hiring.model.*;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringRewardEligibilityRepository;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringVerificationRepository;
import com.hyrrapp.modules.referral.hiring.repository.ReferralJoiningConfirmationRepository;
import com.hyrrapp.modules.referral.hiring.service.impl.HiringOutcomeVerificationServiceImpl;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 34: Verified Hiring & Joining Confirmation Service Test Suite")
class HiringOutcomeVerificationServiceTest {

    @Mock
    private ReferralHiringVerificationRepository verificationRepository;
    @Mock
    private ReferralJoiningConfirmationRepository joiningConfirmationRepository;
    @Mock
    private ReferralHiringRewardEligibilityRepository eligibilityRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private JobOfferRepository jobOfferRepository;
    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;
    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;
    @Mock
    private ReferralBountyRuleRepository bountyRuleRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ReferralLifecycleService referralLifecycleService;
    @Mock
    private TransactionalOutboxService outboxService;

    private ObjectMapper objectMapper;
    private HiringOutcomeVerificationServiceImpl service;

    private UserPrincipal adminPrincipal;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new HiringOutcomeVerificationServiceImpl(
                verificationRepository,
                joiningConfirmationRepository,
                eligibilityRepository,
                jobApplicationRepository,
                jobOfferRepository,
                linkageRepository,
                referralSubmissionRepository,
                bountyRuleRepository,
                userRepository,
                referralLifecycleService,
                outboxService,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("recruiter@company.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();
    }

    @Test
    @DisplayName("verifyHiringOutcome: Valid offer acceptance verifies successfully and evaluates reward")
    void verifyHiringOutcome_Success() {
        Long applicationId = 101L;
        JobApplication application = new JobApplication();
        application.setId(applicationId);
        application.setCompanyId(10L);
        application.setJobId(200L);
        application.setUserId(300L);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .id(1L)
                .jobApplicationId(applicationId)
                .referralSubmissionId(500L)
                .isAuthoritative(true)
                .build();

        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(500L)
                .companyId(10L)
                .campaignId(400L)
                .referrerUserId(999L)
                .candidateUserId(300L)
                .submissionStatus(ReferralStatus.ACCEPTED)
                .build();

        JobOffer offer = new JobOffer();
        offer.setId(55L);
        offer.setApplicationId(applicationId);
        offer.setStatus(OfferStatus.ACCEPTED);
        offer.setVersion(1L);

        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(application));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(500L)).thenReturn(Optional.of(submission));
        when(jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId)).thenReturn(Optional.of(offer));
        when(verificationRepository.findByJobApplicationIdAndOfferIdAndOfferVersion(applicationId, 55L, 1)).thenReturn(Optional.empty());

        when(verificationRepository.save(any(ReferralHiringVerificationEntity.class))).thenAnswer(invocation -> {
            ReferralHiringVerificationEntity saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });
        when(verificationRepository.findById(10L)).thenAnswer(i -> Optional.of(
                ReferralHiringVerificationEntity.builder()
                        .id(10L)
                        .jobApplicationId(applicationId)
                        .referralSubmissionId(500L)
                        .status(HiringVerificationStatus.VERIFIED)
                        .build()
        ));

        // Bounty rule for reward evaluation
        ReferralBountyRuleEntity rule = ReferralBountyRuleEntity.builder()
                .id(88L)
                .ruleName("Offer Acceptance Bonus")
                .bountyAmount(new BigDecimal("250.00"))
                .currency("USD")
                .status(BountyRuleStatus.ACTIVE)
                .build();
        when(bountyRuleRepository.findCandidateRulesForEvaluation(eq(10L), eq(400L), eq(200L), eq(RewardMilestone.OFFER_ACCEPTED)))
                .thenReturn(List.of(rule));
        when(eligibilityRepository.save(any(ReferralHiringRewardEligibilityEntity.class))).thenAnswer(invocation -> {
            ReferralHiringRewardEligibilityEntity saved = invocation.getArgument(0);
            saved.setId(123L);
            return saved;
        });

        HiringVerificationDto result = service.verifyHiringOutcome(applicationId, VerifyHiringRequest.builder().build(), recruiterPrincipal);

        assertNotNull(result);
        assertEquals(HiringVerificationStatus.VERIFIED, result.getStatus());
        assertEquals(55L, result.getOfferId());
        verify(verificationRepository).save(any(ReferralHiringVerificationEntity.class));
        verify(outboxService, atLeastOnce()).recordEnvelope(any());
    }

    @Test
    @DisplayName("verifyHiringOutcome: Unreferred application throws ReferralValidationException")
    void verifyHiringOutcome_UnreferredApplication_ThrowsException() {
        Long applicationId = 102L;
        JobApplication application = new JobApplication();
        application.setId(applicationId);
        application.setCompanyId(10L);

        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(application));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.empty());

        assertThrows(ReferralValidationException.class, () ->
                service.verifyHiringOutcome(applicationId, VerifyHiringRequest.builder().build(), recruiterPrincipal));
    }

    @Test
    @DisplayName("verifyHiringOutcome: Offer not accepted throws ReferralValidationException")
    void verifyHiringOutcome_OfferNotAccepted_ThrowsException() {
        Long applicationId = 103L;
        JobApplication application = new JobApplication();
        application.setId(applicationId);
        application.setCompanyId(10L);

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .id(1L)
                .jobApplicationId(applicationId)
                .referralSubmissionId(500L)
                .isAuthoritative(true)
                .build();

        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(500L)
                .companyId(10L)
                .submissionStatus(ReferralStatus.ACCEPTED)
                .build();

        JobOffer offer = new JobOffer();
        offer.setId(56L);
        offer.setApplicationId(applicationId);
        offer.setStatus(OfferStatus.PENDING_APPROVAL); // NOT ACCEPTED

        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(application));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(500L)).thenReturn(Optional.of(submission));
        when(jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId)).thenReturn(Optional.of(offer));

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                service.verifyHiringOutcome(applicationId, VerifyHiringRequest.builder().build(), recruiterPrincipal));

        assertTrue(ex.getMessage().contains("must be ACCEPTED"));
    }

    @Test
    @DisplayName("confirmJoining: Valid confirmed Day 1 joining triggers lifecycle complete and reward")
    void confirmJoining_Success() {
        Long applicationId = 101L;
        JobApplication application = new JobApplication();
        application.setId(applicationId);
        application.setCompanyId(10L);
        application.setJobId(200L);
        application.setUserId(300L);

        ReferralHiringVerificationEntity verification = ReferralHiringVerificationEntity.builder()
                .id(10L)
                .jobApplicationId(applicationId)
                .referralSubmissionId(500L)
                .candidateUserId(300L)
                .status(HiringVerificationStatus.VERIFIED)
                .build();

        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(application));
        when(verificationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(applicationId, HiringVerificationStatus.VERIFIED))
                .thenReturn(Optional.of(verification));
        when(joiningConfirmationRepository.findByJobApplicationIdAndHiringVerificationId(applicationId, 10L))
                .thenReturn(Optional.empty());

        when(joiningConfirmationRepository.save(any(ReferralJoiningConfirmationEntity.class))).thenAnswer(invocation -> {
            ReferralJoiningConfirmationEntity saved = invocation.getArgument(0);
            saved.setId(20L);
            return saved;
        });
        when(joiningConfirmationRepository.findById(20L)).thenAnswer(i -> Optional.of(
                ReferralJoiningConfirmationEntity.builder()
                        .id(20L)
                        .jobApplicationId(applicationId)
                        .referralSubmissionId(500L)
                        .status(JoiningConfirmationStatus.CONFIRMED)
                        .build()
        ));

        // Linkage and submission for downstream reward evaluation
        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .referralSubmissionId(500L)
                .isAuthoritative(true)
                .build();
        ReferralSubmissionEntity submission = ReferralSubmissionEntity.builder()
                .id(500L)
                .companyId(10L)
                .campaignId(400L)
                .referrerUserId(999L)
                .candidateUserId(300L)
                .submissionStatus(ReferralStatus.ACCEPTED)
                .build();
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)).thenReturn(Optional.of(linkage));
        when(referralSubmissionRepository.findById(500L)).thenReturn(Optional.of(submission));

        ReferralBountyRuleEntity rule = ReferralBountyRuleEntity.builder()
                .id(89L)
                .ruleName("Day 1 Start Reward")
                .bountyAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .build();
        when(bountyRuleRepository.findCandidateRulesForEvaluation(eq(10L), eq(400L), eq(200L), eq(RewardMilestone.CANDIDATE_HIRED)))
                .thenReturn(List.of(rule));
        when(eligibilityRepository.save(any(ReferralHiringRewardEligibilityEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ConfirmJoiningRequest request = ConfirmJoiningRequest.builder()
                .actualJoiningDate(LocalDate.now())
                .confirmationSource(ConfirmationSource.RECRUITER_CONFIRMED)
                .confirmationNotes("Candidate arrived and onboarded on Day 1")
                .build();

        JoiningConfirmationDto result = service.confirmJoining(applicationId, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(JoiningConfirmationStatus.CONFIRMED, result.getStatus());
        assertEquals(LocalDate.now(), result.getActualJoiningDate());
        verify(referralLifecycleService).executeTransition(eq(500L), any(), eq(recruiterPrincipal));
        verify(joiningConfirmationRepository).save(any(ReferralJoiningConfirmationEntity.class));
    }

    @Test
    @DisplayName("confirmJoining: Future date throws ReferralValidationException")
    void confirmJoining_FutureDate_ThrowsException() {
        ConfirmJoiningRequest request = ConfirmJoiningRequest.builder()
                .actualJoiningDate(LocalDate.now().plusDays(5)) // Future!
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                service.confirmJoining(101L, request, recruiterPrincipal));

        assertTrue(ex.getMessage().contains("cannot be in the future"));
    }

    @Test
    @DisplayName("confirmJoining: Hiring outcome not verified throws ReferralValidationException")
    void confirmJoining_NotVerified_ThrowsException() {
        Long applicationId = 104L;
        JobApplication application = new JobApplication();
        application.setId(applicationId);
        application.setCompanyId(10L);

        when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(application));
        when(verificationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(applicationId, HiringVerificationStatus.VERIFIED))
                .thenReturn(Optional.empty());

        ConfirmJoiningRequest request = ConfirmJoiningRequest.builder()
                .actualJoiningDate(LocalDate.now())
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                service.confirmJoining(applicationId, request, recruiterPrincipal));

        assertTrue(ex.getMessage().contains("Hiring outcome has not been verified"));
    }

    @Test
    @DisplayName("revokeJoiningConfirmation: Successfully revokes confirmation and downstream candidate reward")
    void revokeJoiningConfirmation_Success() {
        Long confirmationId = 20L;
        ReferralJoiningConfirmationEntity confirmation = ReferralJoiningConfirmationEntity.builder()
                .id(confirmationId)
                .jobApplicationId(101L)
                .referralSubmissionId(500L)
                .companyId(10L)
                .status(JoiningConfirmationStatus.CONFIRMED)
                .build();

        when(joiningConfirmationRepository.findById(confirmationId)).thenReturn(Optional.of(confirmation));
        when(joiningConfirmationRepository.save(any(ReferralJoiningConfirmationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReferralHiringRewardEligibilityEntity reward = ReferralHiringRewardEligibilityEntity.builder()
                .id(77L)
                .referralSubmissionId(500L)
                .jobApplicationId(101L)
                .qualifyingMilestone(HiringRewardMilestone.CANDIDATE_HIRED)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .build();
        when(eligibilityRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(500L, 101L, HiringRewardMilestone.CANDIDATE_HIRED))
                .thenReturn(Optional.of(reward));

        RevokeJoiningRequest request = RevokeJoiningRequest.builder()
                .revocationReason("Candidate backed out before Day 1 ended")
                .build();

        JoiningConfirmationDto result = service.revokeJoiningConfirmation(confirmationId, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(JoiningConfirmationStatus.REVOKED, result.getStatus());
        assertEquals(HiringRewardEligibilityStatus.REVOKED, reward.getStatus());
        verify(joiningConfirmationRepository).save(confirmation);
        verify(eligibilityRepository).save(reward);
    }

    @Test
    @DisplayName("getHiringDecisionExplanation: Returns complete audit explanation checklist")
    void getHiringDecisionExplanation_ReturnsChecklist() {
        Long eligibilityId = 55L;
        ReferralHiringRewardEligibilityEntity eligibility = ReferralHiringRewardEligibilityEntity.builder()
                .id(eligibilityId)
                .referralSubmissionId(500L)
                .jobApplicationId(101L)
                .candidateUserId(300L)
                .companyId(10L)
                .bountyRuleId(88L)
                .ruleVersion(1)
                .qualifyingMilestone(HiringRewardMilestone.OFFER_ACCEPTED)
                .status(HiringRewardEligibilityStatus.ELIGIBLE)
                .rewardAmount(new BigDecimal("250.00"))
                .currency("USD")
                .decisionReason("Offer milestone validated")
                .build();

        when(eligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(eligibility));
        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(new JobApplication()));
        when(referralSubmissionRepository.findById(500L)).thenReturn(Optional.of(
                ReferralSubmissionEntity.builder().id(500L).referrerUserId(999L).build()));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(101L))
                .thenReturn(Optional.of(new ReferralApplicationLinkageEntity()));
        when(verificationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(101L, HiringVerificationStatus.VERIFIED))
                .thenReturn(Optional.of(new ReferralHiringVerificationEntity()));

        HiringDecisionExplanationDto explanation = service.getHiringDecisionExplanation(eligibilityId, adminPrincipal);

        assertNotNull(explanation);
        assertEquals(eligibilityId, explanation.getEligibilityId());
        assertEquals(HiringRewardEligibilityStatus.ELIGIBLE, explanation.getStatus());
        assertNotNull(explanation.getChecklist());
        assertFalse(explanation.getChecklist().isEmpty());
    }

    @Test
    @DisplayName("resolvePendingRewardEligibility: Admin successfully approves pending review record")
    void resolvePendingRewardEligibility_Success() {
        Long eligibilityId = 66L;
        ReferralHiringRewardEligibilityEntity eligibility = ReferralHiringRewardEligibilityEntity.builder()
                .id(eligibilityId)
                .companyId(10L)
                .qualifyingMilestone(HiringRewardMilestone.OFFER_ACCEPTED)
                .status(HiringRewardEligibilityStatus.REQUIRES_REVIEW)
                .rewardAmount(new BigDecimal("500.00"))
                .build();

        when(eligibilityRepository.findById(eligibilityId)).thenReturn(Optional.of(eligibility));
        when(eligibilityRepository.save(any(ReferralHiringRewardEligibilityEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ResolveHiringRewardRequest request = ResolveHiringRewardRequest.builder()
                .decision(HiringRewardEligibilityStatus.ELIGIBLE)
                .resolutionNotes("Admin manual review approved following compensation sign-off")
                .build();

        HiringRewardEligibilityDto result = service.resolvePendingRewardEligibility(eligibilityId, request, adminPrincipal);

        assertNotNull(result);
        assertEquals(HiringRewardEligibilityStatus.ELIGIBLE, result.getStatus());
        verify(eligibilityRepository).save(eligibility);
        verify(outboxService).recordEnvelope(any());
    }
}

