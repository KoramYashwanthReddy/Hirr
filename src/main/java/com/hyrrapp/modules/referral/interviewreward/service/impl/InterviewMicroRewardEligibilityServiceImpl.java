package com.hyrrapp.modules.referral.interviewreward.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.interviewreward.dto.*;
import com.hyrrapp.modules.referral.interviewreward.entity.ReferralInterviewRewardEligibilityEntity;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import com.hyrrapp.modules.referral.interviewreward.repository.ReferralInterviewRewardEligibilityRepository;
import com.hyrrapp.modules.referral.interviewreward.service.InterviewMicroRewardEligibilityService;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.repository.ReferralBountyRuleRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class InterviewMicroRewardEligibilityServiceImpl implements InterviewMicroRewardEligibilityService {

    private final ReferralInterviewRewardEligibilityRepository eligibilityRepository;
    private final InterviewRepository interviewRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralBountyRuleRepository bountyRuleRepository;
    private final UserRepository userRepository;
    private final TransactionalOutboxService outboxService;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService creditAwardIntegrationService;

    @Override
    @Transactional
    public InterviewRewardEligibilityDto evaluateInterviewMilestone(
            Long interviewId,
            InterviewRewardMilestone milestone,
            String sourceEventId,
            String correlationId,
            String idempotencyKey) {

        if (interviewId == null || milestone == null) {
            throw new IllegalArgumentException("interviewId and qualifyingMilestone are required");
        }

        // 1. Idempotency Check
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            Optional<ReferralInterviewRewardEligibilityEntity> existing =
                    eligibilityRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                log.info("Returning cached eligibility decision for idempotencyKey: {}", idempotencyKey);
                return toDto(existing.get());
            }
        }

        // 2. Load Interview
        Interview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null) {
            log.warn("Interview not found: {}", interviewId);
            return null;
        }

        Long applicationId = interview.getApplicationId();
        if (applicationId == null) {
            log.warn("Interview {} is missing an applicationId", interviewId);
            return null;
        }

        // 3. Load Application
        JobApplication application = jobApplicationRepository.findById(applicationId).orElse(null);
        if (application == null) {
            log.warn("JobApplication {} not found for interview {}", applicationId, interviewId);
            return null;
        }

        // 4. Validate Authoritative Referral Linkage (Module 30)
        Optional<ReferralApplicationLinkageEntity> linkageOpt =
                linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId);

        if (linkageOpt.isEmpty()) {
            log.debug("Application {} has no authoritative referral linkage; candidate not referred", applicationId);
            return null; // Not referred, no eligibility record to create
        }

        ReferralApplicationLinkageEntity linkage = linkageOpt.get();
        Long submissionId = linkage.getReferralSubmissionId();

        // Check if an eligibility record already exists for this (referral, interview, milestone)
        Optional<ReferralInterviewRewardEligibilityEntity> existingRecord =
                eligibilityRepository.findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(
                        submissionId, interviewId, milestone);

        if (existingRecord.isPresent()) {
            ReferralInterviewRewardEligibilityEntity entity = existingRecord.get();
            // If already resolved or eligible, return without re-evaluating
            if (entity.getStatus() == InterviewRewardEligibilityStatus.ELIGIBLE ||
                entity.getStatus() == InterviewRewardEligibilityStatus.SUPERSEDED) {
                log.info("Eligibility record already finalized for referral {} interview {} milestone {}",
                        submissionId, interviewId, milestone);
                return toDto(entity);
            }
        }

        // 5. Load Referral Submission
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(submissionId).orElse(null);
        if (submission == null) {
            log.warn("ReferralSubmission {} not found for linkage {}", submissionId, linkage.getId());
            return null;
        }

        // 6. Execute Evaluation Pipeline
        EvaluationContext context = new EvaluationContext();
        context.interview = interview;
        context.application = application;
        context.linkage = linkage;
        context.submission = submission;
        context.milestone = milestone;
        context.sourceEventId = sourceEventId;
        context.correlationId = correlationId;
        context.idempotencyKey = idempotencyKey;

        ReferralInterviewRewardEligibilityEntity entity = performEvaluation(context, existingRecord.orElse(null));

        try {
            ReferralInterviewRewardEligibilityEntity saved = eligibilityRepository.save(entity);
            log.info("Persisted interview reward eligibility decision: id={}, status={}, reason={}",
                    saved.getId(), saved.getStatus(), saved.getDecisionReason());

            if (creditAwardIntegrationService != null
                    && saved.getStatus() == InterviewRewardEligibilityStatus.ELIGIBLE
                    && saved.getCreditAwardReference() == null
                    && submission.getReferrerUserId() != null
                    && saved.getCreditRewardQuantity() != null
                    && saved.getCreditRewardQuantity().compareTo(BigDecimal.ZERO) > 0) {
                try {
                    var awardDto = creditAwardIntegrationService.issueCreditAward(
                            com.hyrrapp.modules.referral.credits.dto.IssueReferralCreditAwardRequest.builder()
                                    .companyId(saved.getCompanyId())
                                    .campaignId(saved.getCampaignId())
                                    .jobId(saved.getJobId())
                                    .referralSubmissionId(saved.getReferralSubmissionId())
                                    .referrerUserId(submission.getReferrerUserId())
                                    .candidateUserId(saved.getCandidateUserId())
                                    .sourceType(com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType.REFERRAL_INTERVIEW_MICRO_REWARD)
                                    .sourceEligibilityType("INTERVIEW_MICRO_REWARD")
                                    .sourceEligibilityId(saved.getId())
                                    .qualifyingMilestone(mapToRewardMilestone(milestone))
                                    .explicitCreditQuantity(saved.getCreditRewardQuantity())
                                    .retentionDaysOverride(0)
                                    .retentionAlreadySatisfied(true)
                                    .sourceEventId(saved.getSourceEventId())
                                    .idempotencyKey("INT-ELIG-CRED-" + saved.getReferralSubmissionId() + "-" + interviewId + "-" + milestone.name())
                                    .build(),
                            null
                    );
                    saved.setCreditAwardReference(awardDto.getCreditAwardReference());
                    saved.setCreditLifecycleState(awardDto.getLifecycleState().name());
                    saved = eligibilityRepository.save(saved);
                } catch (Exception ex) {
                    log.warn("Non-fatal warning issuing credit award for interview eligibility {}: {}",
                            saved.getId(), ex.getMessage());
                }
            }

            // 7. Emit Downstream Domain Event if ELIGIBLE or REQUIRES_REVIEW
            if (saved.getStatus() == InterviewRewardEligibilityStatus.ELIGIBLE ||
                saved.getStatus() == InterviewRewardEligibilityStatus.REQUIRES_REVIEW) {
                publishDownstreamEligibilityEvent(saved);
            }

            return toDto(saved);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent duplicate eligibility insert caught by unique constraint uk_ref_int_rew_milestone: {}",
                    ex.getMessage());
            return eligibilityRepository.findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(
                    submissionId, interviewId, milestone).map(this::toDto).orElse(null);
        }
    }

    private ReferralInterviewRewardEligibilityEntity performEvaluation(
            EvaluationContext ctx,
            ReferralInterviewRewardEligibilityEntity existing) {

        ReferralInterviewRewardEligibilityEntity entity = existing != null ? existing : new ReferralInterviewRewardEligibilityEntity();
        entity.setReferralSubmissionId(ctx.submission.getId());
        entity.setJobApplicationId(ctx.application.getId());
        entity.setInterviewId(ctx.interview.getId());
        entity.setCandidateUserId(ctx.application.getUserId());
        entity.setCompanyId(ctx.submission.getCompanyId());
        entity.setCampaignId(ctx.submission.getCampaignId());
        entity.setJobId(ctx.submission.getJobId());
        entity.setQualifyingMilestone(ctx.milestone);
        entity.setSourceEventId(ctx.sourceEventId);
        entity.setCorrelationId(ctx.correlationId);
        entity.setIdempotencyKey(ctx.idempotencyKey);

        // Check 1: Referral Lifecycle Disqualification
        if (ctx.submission.getLifecycleStatus() == ReferralLifecycleState.DISQUALIFIED) {
            entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Referral is in terminal DISQUALIFIED state");
            entity.setRewardAmount(BigDecimal.ZERO);
            return entity;
        }

        // Check 2: Self-Referral Fraud Policy
        boolean isSelfReferral = false;
        if (ctx.submission.getReferrerUserId() != null) {
            if (ctx.submission.getReferrerUserId().equals(ctx.application.getUserId()) ||
                ctx.submission.getReferrerUserId().equals(ctx.submission.getCandidateUserId())) {
                isSelfReferral = true;
            } else if (ctx.submission.getCandidateEmail() != null && userRepository != null) {
                isSelfReferral = userRepository.findById(ctx.submission.getReferrerUserId())
                        .map(u -> u.getEmail() != null && ctx.submission.getCandidateEmail().equalsIgnoreCase(u.getEmail()))
                        .orElse(false);
            }
        }
        if (isSelfReferral) {
            entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Self-referral policy violation detected: referrer identity matches candidate");
            entity.setRewardAmount(BigDecimal.ZERO);
            return entity;
        }

        // Check 3: Active Fraud Review Flag
        if (ctx.submission.getLifecycleStatus() == ReferralLifecycleState.REQUIRES_REVIEW) {
            entity.setStatus(InterviewRewardEligibilityStatus.REQUIRES_REVIEW);
            entity.setDecisionReason("Referral is currently flagged for fraud review");
            entity.setRewardAmount(BigDecimal.ZERO);
            return entity;
        }

        // Check 4: Interview Cancellation
        if (ctx.interview.getStatus() == InterviewStatus.CANCELLED) {
            entity.setStatus(existing != null && existing.getStatus() == InterviewRewardEligibilityStatus.ELIGIBLE
                    ? InterviewRewardEligibilityStatus.REVOKED
                    : InterviewRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Interview was cancelled before milestone requirements were satisfied");
            entity.setRewardAmount(BigDecimal.ZERO);
            return entity;
        }

        // Check 5: Interview Status vs Milestone Invariants
        if (ctx.milestone == InterviewRewardMilestone.INTERVIEW_COMPLETED ||
            ctx.milestone == InterviewRewardMilestone.FIRST_INTERVIEW_COMPLETED) {
            if (ctx.interview.getStatus() != InterviewStatus.COMPLETED) {
                entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
                entity.setDecisionReason("Scheduled interview alone does not satisfy completed interview milestone requirements");
                entity.setRewardAmount(BigDecimal.ZERO);
                return entity;
            }

            if (ctx.milestone == InterviewRewardMilestone.FIRST_INTERVIEW_COMPLETED) {
                List<Interview> priorInterviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(ctx.application.getId());
                boolean isFirstCompleted = true;
                for (Interview past : priorInterviews) {
                    if (!past.getId().equals(ctx.interview.getId()) && past.getStatus() == InterviewStatus.COMPLETED) {
                        if (past.getScheduledAt() != null && ctx.interview.getScheduledAt() != null &&
                            past.getScheduledAt().isBefore(ctx.interview.getScheduledAt())) {
                            isFirstCompleted = false;
                            break;
                        }
                    }
                }
                if (!isFirstCompleted) {
                    entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
                    entity.setDecisionReason("An earlier interview round was already completed for this application");
                    entity.setRewardAmount(BigDecimal.ZERO);
                    return entity;
                }
            }
        }

        // Check 6: Resolve Applicable Bounty Rule
        RewardMilestone targetMilestone = mapToRewardMilestone(ctx.milestone);
        List<ReferralBountyRuleEntity> candidateRules = bountyRuleRepository.findCandidateRulesForEvaluation(
                ctx.submission.getCompanyId(),
                ctx.submission.getCampaignId(),
                ctx.submission.getJobId(),
                targetMilestone
        );

        if (candidateRules.isEmpty()) {
            entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("No active bounty rule configured for milestone " + ctx.milestone + " in campaign " + ctx.submission.getCampaignId());
            entity.setRewardAmount(BigDecimal.ZERO);
            entity.setRuleId(null);
            entity.setRuleVersion(1);
            return entity;
        }

        ReferralBountyRuleEntity matchingRule = candidateRules.get(0);
        entity.setRuleId(matchingRule.getId());
        entity.setRuleVersion(matchingRule.getRuleVersion() != null ? matchingRule.getRuleVersion() : 1);
        entity.setRewardAmount(matchingRule.getBountyAmount() != null ? matchingRule.getBountyAmount() : BigDecimal.ZERO);
        entity.setCurrency(matchingRule.getCurrency() != null ? matchingRule.getCurrency() : "USD");
        entity.setRewardUnitType(matchingRule.getRewardUnitType() != null
                ? matchingRule.getRewardUnitType()
                : com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS);
        entity.setCreditRewardQuantity(matchingRule.getCreditRewardQuantity() != null
                ? matchingRule.getCreditRewardQuantity()
                : BigDecimal.ZERO);

        // Check 7: Per-Referral Caps (Default limit: 1 qualifying interview reward per referral unless specified)
        long priorEligibleCount = eligibilityRepository.countByReferralSubmissionIdAndStatus(
                ctx.submission.getId(), InterviewRewardEligibilityStatus.ELIGIBLE);

        if (priorEligibleCount >= 1 && (existing == null || existing.getStatus() != InterviewRewardEligibilityStatus.ELIGIBLE)) {
            entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Maximum qualifying interview micro-reward cap (1) reached for this referral submission");
            return entity;
        }

        // Check 8: Rule-Mandated Manual Review
        boolean manualReviewRequired = false;
        if (matchingRule.getConditionsJson() != null && matchingRule.getConditionsJson().contains("\"manualReviewRequired\":true")) {
            manualReviewRequired = true;
        }

        if (manualReviewRequired) {
            entity.setStatus(InterviewRewardEligibilityStatus.REQUIRES_REVIEW);
            entity.setDecisionReason("Bounty rule policy mandates administrative manual review before reward qualification");
        } else {
            entity.setStatus(InterviewRewardEligibilityStatus.ELIGIBLE);
            entity.setDecisionReason("Interview milestone " + ctx.milestone + " validated successfully under rule '" + matchingRule.getRuleName() + "' (v" + entity.getRuleVersion() + ")");
        }

        return entity;
    }

    private RewardMilestone mapToRewardMilestone(InterviewRewardMilestone milestone) {
        return switch (milestone) {
            case INTERVIEW_SCHEDULED -> RewardMilestone.INTERVIEW_SCHEDULED;
            case FIRST_INTERVIEW_COMPLETED -> RewardMilestone.FIRST_INTERVIEW_COMPLETED;
            case INTERVIEW_COMPLETED -> RewardMilestone.INTERVIEW_COMPLETED;
        };
    }

    private void publishDownstreamEligibilityEvent(ReferralInterviewRewardEligibilityEntity entity) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("eligibilityId", entity.getId());
        payload.put("referralSubmissionId", entity.getReferralSubmissionId());
        payload.put("jobApplicationId", entity.getJobApplicationId());
        payload.put("interviewId", entity.getInterviewId());
        payload.put("candidateUserId", entity.getCandidateUserId());
        payload.put("companyId", entity.getCompanyId());
        payload.put("campaignId", entity.getCampaignId());
        payload.put("qualifyingMilestone", entity.getQualifyingMilestone().name());
        payload.put("status", entity.getStatus().name());
        payload.put("rewardAmount", entity.getRewardAmount());
        payload.put("currency", entity.getCurrency());
        payload.put("ruleId", entity.getRuleId());
        payload.put("ruleVersion", entity.getRuleVersion());
        payload.put("decisionReason", entity.getDecisionReason());
        payload.put("correlationId", entity.getCorrelationId());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.INTERVIEW_MICRO_REWARD_ELIGIBILITY_DETERMINED.name())
                .aggregateType("INTERVIEW_REWARD_ELIGIBILITY")
                .aggregateId(String.valueOf(entity.getId()))
                .tenantId(entity.getCompanyId())
                .correlationId(entity.getCorrelationId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted downstream event INTERVIEW_MICRO_REWARD_ELIGIBILITY_DETERMINED for eligibility {}", entity.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewRewardEligibilityDto getEligibilityForInterview(Long interviewId, UserPrincipal principal) {
        List<ReferralInterviewRewardEligibilityEntity> list = eligibilityRepository.findByInterviewId(interviewId);
        if (list.isEmpty()) {
            throw new ReferralNotFoundException("No interview reward eligibility found for interview: " + interviewId);
        }
        ReferralInterviewRewardEligibilityEntity entity = list.get(0);
        verifyAccess(entity, principal);
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewRewardEligibilityDto> getEligibilitiesForApplication(Long applicationId, UserPrincipal principal) {
        List<ReferralInterviewRewardEligibilityEntity> list = eligibilityRepository.findByJobApplicationId(applicationId);
        if (!list.isEmpty()) {
            verifyAccess(list.get(0), principal);
        }
        return list.stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewRewardEligibilityDto> getEligibilitiesForReferral(Long referralSubmissionId, UserPrincipal principal) {
        List<ReferralInterviewRewardEligibilityEntity> list = eligibilityRepository.findByReferralSubmissionId(referralSubmissionId);
        if (!list.isEmpty()) {
            verifyAccess(list.get(0), principal);
        }
        return list.stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewRewardEligibilityDto getEligibilityById(Long eligibilityId, UserPrincipal principal) {
        ReferralInterviewRewardEligibilityEntity entity = eligibilityRepository.findById(eligibilityId)
                .orElseThrow(() -> new ReferralNotFoundException("Interview reward eligibility not found: " + eligibilityId));
        verifyAccess(entity, principal);
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewRewardDecisionExplanationDto getDecisionExplanation(Long eligibilityId, UserPrincipal principal) {
        ReferralInterviewRewardEligibilityEntity entity = eligibilityRepository.findById(eligibilityId)
                .orElseThrow(() -> new ReferralNotFoundException("Interview reward eligibility not found: " + eligibilityId));
        verifyAccess(entity, principal);

        List<InterviewRewardDecisionExplanationDto.ExplanationChecklistItem> items = new ArrayList<>();

        boolean isEligible = entity.getStatus() == InterviewRewardEligibilityStatus.ELIGIBLE;

        items.add(InterviewRewardDecisionExplanationDto.ExplanationChecklistItem.builder()
                .checkName("Referral Attribution")
                .passed(true)
                .details("Authoritative recruitment linkage established for application " + entity.getJobApplicationId())
                .build());

        items.add(InterviewRewardDecisionExplanationDto.ExplanationChecklistItem.builder()
                .checkName("Fraud & Self-Referral Clearance")
                .passed(entity.getStatus() != InterviewRewardEligibilityStatus.INELIGIBLE || !entity.getDecisionReason().contains("Self-referral"))
                .details("Validated against self-referral checks and tenant risk policies")
                .build());

        items.add(InterviewRewardDecisionExplanationDto.ExplanationChecklistItem.builder()
                .checkName("Interview Milestone Status")
                .passed(entity.getStatus() != InterviewRewardEligibilityStatus.INELIGIBLE || !entity.getDecisionReason().contains("Scheduled interview alone"))
                .details("Milestone evaluated: " + entity.getQualifyingMilestone())
                .build());

        items.add(InterviewRewardDecisionExplanationDto.ExplanationChecklistItem.builder()
                .checkName("Bounty Rule Configuration")
                .passed(entity.getRuleId() != null)
                .details(entity.getRuleId() != null
                        ? "Governed by rule #" + entity.getRuleId() + " (v" + entity.getRuleVersion() + ")"
                        : "No active bounty rule configured")
                .build());

        return InterviewRewardDecisionExplanationDto.builder()
                .eligibilityId(entity.getId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .interviewId(entity.getInterviewId())
                .milestone(entity.getQualifyingMilestone())
                .status(entity.getStatus())
                .rewardAmount(entity.getRewardAmount())
                .currency(entity.getCurrency())
                .ruleId(entity.getRuleId())
                .ruleVersion(entity.getRuleVersion())
                .decisionReason(entity.getDecisionReason())
                .checklist(items)
                .build();
    }

    @Override
    @Transactional
    public InterviewRewardEligibilityDto reevaluateEligibility(Long eligibilityId, UserPrincipal principal) {
        ReferralInterviewRewardEligibilityEntity entity = eligibilityRepository.findById(eligibilityId)
                .orElseThrow(() -> new ReferralNotFoundException("Interview reward eligibility not found: " + eligibilityId));
        verifyRecruiterOrAdminAccess(entity, principal);

        log.info("User {} requesting re-evaluation for eligibility record {}",
                principal != null ? principal.getId() : "system", eligibilityId);

        return evaluateInterviewMilestone(
                entity.getInterviewId(),
                entity.getQualifyingMilestone(),
                entity.getSourceEventId(),
                entity.getCorrelationId(),
                entity.getIdempotencyKey()
        );
    }

    @Override
    @Transactional
    public InterviewRewardEligibilityDto resolvePendingEligibility(
            Long eligibilityId, ResolveInterviewRewardRequest request, UserPrincipal principal) {

        ReferralInterviewRewardEligibilityEntity entity = eligibilityRepository.findById(eligibilityId)
                .orElseThrow(() -> new ReferralNotFoundException("Interview reward eligibility not found: " + eligibilityId));
        verifyAdminAccess(principal);

        if (entity.getStatus() != InterviewRewardEligibilityStatus.REQUIRES_REVIEW &&
            entity.getStatus() != InterviewRewardEligibilityStatus.PENDING_VALIDATION) {
            throw new ReferralValidationException("INVALID_STATUS_FOR_RESOLUTION",
                    "Eligibility record is not in a resolvable state: " + entity.getStatus());
        }

        String decision = request.getDecision().trim().toUpperCase();
        if ("APPROVE".equals(decision)) {
            entity.setStatus(InterviewRewardEligibilityStatus.ELIGIBLE);
            entity.setDecisionReason("Manually approved by administrator: " + request.getResolutionNotes());
            publishDownstreamEligibilityEvent(entity);
        } else if ("REJECT".equals(decision)) {
            entity.setStatus(InterviewRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Manually rejected by administrator: " + request.getResolutionNotes());
        } else {
            throw new ReferralValidationException("INVALID_DECISION", "Decision must be 'APPROVE' or 'REJECT'");
        }

        entity.setReviewNotes(request.getResolutionNotes());
        entity.setReviewedByUserId(principal != null ? principal.getId() : null);
        entity.setReviewedAt(LocalDateTime.now());

        ReferralInterviewRewardEligibilityEntity saved = eligibilityRepository.save(entity);
        log.info("Resolved pending eligibility {}: new status={}, notes={}",
                eligibilityId, saved.getStatus(), saved.getReviewNotes());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InterviewRewardEligibilityDto> listPendingReview(Long companyId, Pageable pageable, UserPrincipal principal) {
        verifyAdminAccess(principal);
        Page<ReferralInterviewRewardEligibilityEntity> page;
        if (companyId != null) {
            page = eligibilityRepository.findByCompanyIdAndStatus(
                    companyId, InterviewRewardEligibilityStatus.REQUIRES_REVIEW, pageable);
        } else {
            page = eligibilityRepository.findByStatus(InterviewRewardEligibilityStatus.REQUIRES_REVIEW, pageable);
        }
        return page.map(this::toDto);
    }

    private void verifyAccess(ReferralInterviewRewardEligibilityEntity entity, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;

        Long tenantCompanyId = TenantContextHolder.getTenantId();
        if (tenantCompanyId != null && !tenantCompanyId.equals(entity.getCompanyId())) {
            throw new ReferralAccessDeniedException("Cross-tenant access forbidden for reward eligibility: " + entity.getId());
        }

        if (isRecruiter(principal)) return;

        // Referrer access
        ReferralSubmissionEntity sub = referralSubmissionRepository.findById(entity.getReferralSubmissionId()).orElse(null);
        if (sub != null && sub.getReferrerUserId() != null && sub.getReferrerUserId().equals(principal.getId())) {
            return;
        }

        // Candidate access
        if (entity.getCandidateUserId().equals(principal.getId())) {
            return;
        }

        throw new ReferralAccessDeniedException("Unauthorized to view interview reward eligibility: " + entity.getId());
    }

    private void verifyRecruiterOrAdminAccess(ReferralInterviewRewardEligibilityEntity entity, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;
        if (isRecruiter(principal)) {
            Long tenantCompanyId = TenantContextHolder.getTenantId();
            if (tenantCompanyId != null && !tenantCompanyId.equals(entity.getCompanyId())) {
                throw new ReferralAccessDeniedException("Cross-tenant access forbidden");
            }
            return;
        }
        throw new ReferralAccessDeniedException("Only recruiters or administrators can perform this operation");
    }

    private void verifyAdminAccess(UserPrincipal principal) {
        if (principal == null) return;
        if (!isAdmin(principal)) {
            throw new ReferralAccessDeniedException("Only administrators can perform this action");
        }
    }

    private boolean isAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isRecruiter(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }

    private InterviewRewardEligibilityDto toDto(ReferralInterviewRewardEligibilityEntity e) {
        return InterviewRewardEligibilityDto.builder()
                .id(e.getId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .jobApplicationId(e.getJobApplicationId())
                .interviewId(e.getInterviewId())
                .candidateUserId(e.getCandidateUserId())
                .companyId(e.getCompanyId())
                .campaignId(e.getCampaignId())
                .jobId(e.getJobId())
                .qualifyingMilestone(e.getQualifyingMilestone())
                .status(e.getStatus())
                .decisionReason(e.getDecisionReason())
                .ruleId(e.getRuleId())
                .ruleVersion(e.getRuleVersion())
                .rewardAmount(e.getRewardAmount())
                .currency(e.getCurrency())
                .rewardUnitType(e.getRewardUnitType())
                .creditRewardQuantity(e.getCreditRewardQuantity())
                .creditAwardReference(e.getCreditAwardReference())
                .creditLifecycleState(e.getCreditLifecycleState())
                .sourceEventId(e.getSourceEventId())
                .correlationId(e.getCorrelationId())
                .reviewNotes(e.getReviewNotes())
                .reviewedByUserId(e.getReviewedByUserId())
                .reviewedAt(e.getReviewedAt())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private static class EvaluationContext {
        Interview interview;
        JobApplication application;
        ReferralApplicationLinkageEntity linkage;
        ReferralSubmissionEntity submission;
        InterviewRewardMilestone milestone;
        String sourceEventId;
        String correlationId;
        String idempotencyKey;
    }
}
