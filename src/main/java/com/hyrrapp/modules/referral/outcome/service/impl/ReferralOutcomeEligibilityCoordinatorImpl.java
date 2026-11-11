package com.hyrrapp.modules.referral.outcome.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringRewardEligibilityRepository;
import com.hyrrapp.modules.referral.interviewreward.entity.ReferralInterviewRewardEligibilityEntity;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.repository.ReferralInterviewRewardEligibilityRepository;
import com.hyrrapp.modules.referral.lifecycle.dto.ExecuteTransitionRequest;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.entity.ReferralRecruitmentOutcomeEntity;
import com.hyrrapp.modules.referral.outcome.model.OutcomeCategory;
import com.hyrrapp.modules.referral.outcome.model.ReferralPolicyImpact;
import com.hyrrapp.modules.referral.outcome.service.ReferralOutcomeEligibilityCoordinator;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralOutcomeEligibilityCoordinatorImpl implements ReferralOutcomeEligibilityCoordinator {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final ReferralLifecycleService referralLifecycleService;
    private final ReferralInterviewRewardEligibilityRepository interviewRewardRepository;
    private final ReferralHiringRewardEligibilityRepository hiringRewardRepository;
    private final TransactionalOutboxService outboxService;

    @Override
    @Transactional
    public ReferralPolicyImpact coordinateOutcomeImpact(ReferralRecruitmentOutcomeEntity outcome, UserPrincipal principal) {
        if (outcome == null || outcome.getReferralSubmissionId() == null) {
            return ReferralPolicyImpact.NONE;
        }

        Long submissionId = outcome.getReferralSubmissionId();
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(submissionId).orElse(null);
        if (submission == null) {
            log.warn("Referral submission {} not found during outcome impact coordination", submissionId);
            return ReferralPolicyImpact.NONE;
        }

        OutcomeCategory category = outcome.getOutcomeCategory();
        log.info("Coordinating referral policy impact for outcome {} on referral submission {}", category, submissionId);

        return switch (category) {
            case RECRUITER_REJECTED, HIRING_MANAGER_REJECTED -> handleApplicationRejection(outcome, submission, principal);
            case CANDIDATE_WITHDREW -> handleCandidateWithdrawal(outcome, submission, principal);
            case INTERVIEW_CANCELLED -> handleInterviewCancellation(outcome, submission, principal);
            case INTERVIEW_NO_SHOW -> handleInterviewNoShow(outcome, submission, principal);
            case OFFER_WITHDRAWN, OFFER_DECLINED -> handleOfferNegativeOutcome(outcome, submission, principal);
            case JOINING_CANCELLED -> handleJoiningCancelled(outcome, submission, principal);
            case JOB_CANCELLED -> handleJobCancelled(outcome, submission, principal);
            case EMPLOYMENT_EARLY_TERMINATION -> ReferralPolicyImpact.REQUIRES_REVIEW;
            case OUTCOME_CORRECTION -> ReferralPolicyImpact.PRESERVED;
        };
    }

    private ReferralPolicyImpact handleApplicationRejection(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        // Check if referral has other active (non-terminal) linked applications
        List<ReferralApplicationLinkageEntity> linkages =
                linkageRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submission.getId());

        boolean hasOtherActiveApplications = linkages.stream()
                .anyMatch(l -> !Objects.equals(l.getJobApplicationId(), outcome.getJobApplicationId()) && l.getIsAuthoritative());

        // Invalidate unearned pending hiring milestones for this specific application
        invalidatePendingHiringRewards(submission.getId(), outcome.getJobApplicationId(),
                "Application rejected by employer: " + outcome.getReasonDetails());

        if (!hasOtherActiveApplications) {
            try {
                if (submission.getLifecycleStatus() != null && !submission.getLifecycleStatus().isTerminal()) {
                    referralLifecycleService.executeTransition(
                            submission.getId(),
                            ExecuteTransitionRequest.builder()
                                    .transitionId(ReferralTransitionId.TR_DISQUALIFY)
                                    .reason("Candidate application rejected: " + outcome.getReasonDetails())
                                    .idempotencyKey(outcome.getIdempotencyKey() != null ? "LC-DISQ-" + outcome.getIdempotencyKey() : null)
                                    .build(),
                            principal
                    );
                }
            } catch (Exception ex) {
                log.warn("Lifecycle transition to DISQUALIFIED for referral {} encountered: {}", submission.getId(), ex.getMessage());
            }
            return ReferralPolicyImpact.TERMINATED;
        }

        return ReferralPolicyImpact.PRESERVED;
    }

    private ReferralPolicyImpact handleCandidateWithdrawal(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        invalidatePendingHiringRewards(submission.getId(), outcome.getJobApplicationId(),
                "Candidate withdrew application: " + outcome.getReasonDetails());

        try {
            if (submission.getLifecycleStatus() != null && !submission.getLifecycleStatus().isTerminal()) {
                referralLifecycleService.executeTransition(
                        submission.getId(),
                        ExecuteTransitionRequest.builder()
                                .transitionId(ReferralTransitionId.TR_CANCEL)
                                .reason("Candidate voluntarily withdrew application")
                                .idempotencyKey(outcome.getIdempotencyKey() != null ? "LC-CANC-" + outcome.getIdempotencyKey() : null)
                                .build(),
                        principal
                );
            }
        } catch (Exception ex) {
            log.warn("Lifecycle transition to CANCELLED for referral {} encountered: {}", submission.getId(), ex.getMessage());
        }

        return ReferralPolicyImpact.TERMINATED;
    }

    private ReferralPolicyImpact handleInterviewCancellation(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        // Preserves referral lifecycle! An interview cancellation is not an application rejection.
        Long interviewId = outcome.getTargetEntityId();
        if (interviewId != null) {
            interviewRewardRepository.findByInterviewId(interviewId)
                    .forEach(eligibility -> {
                        if (eligibility.getStatus() == InterviewRewardEligibilityStatus.PENDING_VALIDATION ||
                                eligibility.getStatus() == InterviewRewardEligibilityStatus.REQUIRES_REVIEW) {
                            eligibility.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
                            eligibility.setDecisionReason("Interview round cancelled prior to completion");
                            interviewRewardRepository.save(eligibility);
                        }
                    });
        }

        return ReferralPolicyImpact.PRESERVED;
    }

    private ReferralPolicyImpact handleInterviewNoShow(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        Long interviewId = outcome.getTargetEntityId();
        if (interviewId != null) {
            interviewRewardRepository.findByInterviewId(interviewId)
                    .forEach(eligibility -> {
                        eligibility.setStatus(InterviewRewardEligibilityStatus.REQUIRES_REVIEW);
                        eligibility.setDecisionReason("Interview no-show recorded; pending attendance clarification");
                        interviewRewardRepository.save(eligibility);
                    });
        }

        return ReferralPolicyImpact.REQUIRES_REVIEW;
    }

    private ReferralPolicyImpact handleOfferNegativeOutcome(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        // Revoke OFFER_ACCEPTED milestone reward eligibility
        hiringRewardRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                submission.getId(), outcome.getJobApplicationId(), HiringRewardMilestone.OFFER_ACCEPTED)
                .ifPresent(reward -> {
                    reward.setStatus(HiringRewardEligibilityStatus.REVOKED);
                    reward.setDecisionReason("Employment offer " + outcome.getOutcomeCategory() + ": " + outcome.getReasonDetails());
                    hiringRewardRepository.save(reward);
                });

        return ReferralPolicyImpact.REWARD_REVOKED;
    }

    private ReferralPolicyImpact handleJoiningCancelled(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        // Revoke CANDIDATE_HIRED milestone reward eligibility
        hiringRewardRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                submission.getId(), outcome.getJobApplicationId(), HiringRewardMilestone.CANDIDATE_HIRED)
                .ifPresent(reward -> {
                    reward.setStatus(HiringRewardEligibilityStatus.REVOKED);
                    reward.setDecisionReason("Joining confirmation cancelled: " + outcome.getReasonDetails());
                    hiringRewardRepository.save(reward);
                });

        // If referral was previously transitioned to COMPLETED, flag for review
        try {
            if (submission.getLifecycleStatus() == ReferralLifecycleState.COMPLETED) {
                referralLifecycleService.executeTransition(
                        submission.getId(),
                        ExecuteTransitionRequest.builder()
                                .transitionId(ReferralTransitionId.TR_FLAG_FOR_REVIEW)
                                .reason("Day 1 joining confirmation cancelled post-completion")
                                .idempotencyKey(outcome.getIdempotencyKey() != null ? "LC-REV-" + outcome.getIdempotencyKey() : null)
                                .build(),
                        principal
                );
            }
        } catch (Exception ex) {
            log.warn("Lifecycle transition to REQUIRES_REVIEW for referral {} encountered: {}", submission.getId(), ex.getMessage());
        }

        return ReferralPolicyImpact.REWARD_REVOKED;
    }

    private ReferralPolicyImpact handleJobCancelled(
            ReferralRecruitmentOutcomeEntity outcome, ReferralSubmissionEntity submission, UserPrincipal principal) {

        invalidatePendingHiringRewards(submission.getId(), outcome.getJobApplicationId(),
                "Job vacancy cancelled or closed by employer");

        try {
            if (submission.getLifecycleStatus() != null && !submission.getLifecycleStatus().isTerminal()) {
                referralLifecycleService.executeTransition(
                        submission.getId(),
                        ExecuteTransitionRequest.builder()
                                .transitionId(ReferralTransitionId.TR_CANCEL)
                                .reason("Job vacancy closed or cancelled")
                                .idempotencyKey(outcome.getIdempotencyKey() != null ? "LC-JOB-" + outcome.getIdempotencyKey() : null)
                                .build(),
                        principal
                );
            }
        } catch (Exception ex) {
            log.warn("Lifecycle transition on job cancellation for referral {} encountered: {}", submission.getId(), ex.getMessage());
        }

        return ReferralPolicyImpact.TERMINATED;
    }

    @Override
    @Transactional
    public ReferralPolicyImpact coordinateEarlyTerminationImpact(
            ReferralEarlyTerminationEntity termination, UserPrincipal principal) {

        if (termination == null) {
            return ReferralPolicyImpact.NONE;
        }

        boolean retentionMet = termination.getDaysEmployed() >= termination.getRequiredRetentionDays();
        termination.setRetentionPeriodMet(retentionMet);

        if (retentionMet) {
            log.info("Candidate for application {} satisfied the required retention period ({} >= {} days)",
                    termination.getJobApplicationId(), termination.getDaysEmployed(), termination.getRequiredRetentionDays());
            termination.setRewardPolicyImpact(ReferralPolicyImpact.RETENTION_MET);
            return ReferralPolicyImpact.RETENTION_MET;
        }

        // Retention period NOT met: DO NOT perform automatic financial clawback!
        // Instead, mark downstream reward evaluation as REQUIRES_REVIEW and publish review requested event.
        log.warn("Candidate for application {} departed early ({} days employed < {} required days). Requesting manual policy review.",
                termination.getJobApplicationId(), termination.getDaysEmployed(), termination.getRequiredRetentionDays());

        termination.setRewardPolicyImpact(ReferralPolicyImpact.RETENTION_FAILED_REVIEW_REQUESTED);

        hiringRewardRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                termination.getReferralSubmissionId(), termination.getJobApplicationId(), HiringRewardMilestone.CANDIDATE_HIRED)
                .ifPresent(reward -> {
                    reward.setStatus(HiringRewardEligibilityStatus.REQUIRES_REVIEW);
                    reward.setDecisionReason("Candidate departed early after " + termination.getDaysEmployed() +
                            " days (required " + termination.getRequiredRetentionDays() + " days). Policy manual review requested.");
                    reward.setReviewNotes("Early termination recorded on " + termination.getTerminationDate());
                    hiringRewardRepository.save(reward);
                });

        publishReferralOutcomeReviewRequestedEvent(termination);

        return ReferralPolicyImpact.RETENTION_FAILED_REVIEW_REQUESTED;
    }

    private void invalidatePendingHiringRewards(Long submissionId, Long applicationId, String reason) {
        for (HiringRewardMilestone milestone : List.of(HiringRewardMilestone.OFFER_ACCEPTED, HiringRewardMilestone.CANDIDATE_HIRED)) {
            hiringRewardRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                    submissionId, applicationId, milestone)
                    .ifPresent(reward -> {
                        if (reward.getStatus() == HiringRewardEligibilityStatus.PENDING_VALIDATION ||
                                reward.getStatus() == HiringRewardEligibilityStatus.REQUIRES_REVIEW) {
                            reward.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
                            reward.setDecisionReason(reason);
                            hiringRewardRepository.save(reward);
                        }
                    });
        }
    }

    private void publishReferralOutcomeReviewRequestedEvent(ReferralEarlyTerminationEntity termination) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("earlyTerminationId", termination.getId());
        payload.put("jobApplicationId", termination.getJobApplicationId());
        payload.put("referralSubmissionId", termination.getReferralSubmissionId());
        payload.put("joiningConfirmationId", termination.getJoiningConfirmationId());
        payload.put("companyId", termination.getCompanyId());
        payload.put("candidateUserId", termination.getCandidateUserId());
        payload.put("daysEmployed", termination.getDaysEmployed());
        payload.put("requiredRetentionDays", termination.getRequiredRetentionDays());
        payload.put("terminationDate", termination.getTerminationDate().toString());
        payload.put("policyImpact", termination.getRewardPolicyImpact().name());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.REFERRAL_OUTCOME_REVIEW_REQUESTED.name())
                .aggregateType("REFERRAL_EARLY_TERMINATION")
                .aggregateId(String.valueOf(termination.getId()))
                .tenantId(termination.getCompanyId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted REFERRAL_OUTCOME_REVIEW_REQUESTED event for early termination {}", termination.getId());
    }
}