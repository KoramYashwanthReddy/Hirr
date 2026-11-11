package com.hyrrapp.modules.referral.hiring.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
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
import com.hyrrapp.modules.referral.hiring.service.HiringOutcomeVerificationService;
import com.hyrrapp.modules.referral.lifecycle.dto.ExecuteTransitionRequest;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class HiringOutcomeVerificationServiceImpl implements HiringOutcomeVerificationService {

    private final ReferralHiringVerificationRepository verificationRepository;
    private final ReferralJoiningConfirmationRepository joiningConfirmationRepository;
    private final ReferralHiringRewardEligibilityRepository eligibilityRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobOfferRepository jobOfferRepository;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralBountyRuleRepository bountyRuleRepository;
    private final UserRepository userRepository;
    private final ReferralLifecycleService referralLifecycleService;
    private final TransactionalOutboxService outboxService;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService creditAwardIntegrationService;

    @Override
    @Transactional
    public HiringVerificationDto verifyHiringOutcome(Long applicationId, VerifyHiringRequest request, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }
        final VerifyHiringRequest req = request != null ? request : VerifyHiringRequest.builder().build();

        // 1. Idempotency Check
        if (req.getIdempotencyKey() != null && !req.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralHiringVerificationEntity> cached =
                    verificationRepository.findByIdempotencyKey(req.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                log.info("Returning cached hiring verification for idempotencyKey: {}", req.getIdempotencyKey());
                return toVerificationDto(cached.get());
            }
        }

        // 2. Load and Validate Application
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateTenantAccess(application.getCompanyId(), principal);

        // 3. Resolve Authoritative Referral Attribution Linkage
        ReferralApplicationLinkageEntity linkage = linkageRepository
                .findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .orElseThrow(() -> new ReferralValidationException(
                        "Cannot verify hiring outcome: Candidate application " + applicationId + " is not authoritatively linked to any referral submission"));

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(linkage.getReferralSubmissionId())
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found: " + linkage.getReferralSubmissionId()));

        // 4. Resolve Job Offer
        JobOffer offer;
        if (req.getOfferId() != null) {
            offer = jobOfferRepository.findById(req.getOfferId())
                    .orElseThrow(() -> new ReferralNotFoundException("JobOffer not found: " + req.getOfferId()));
            if (!Objects.equals(offer.getApplicationId(), applicationId)) {
                throw new ReferralValidationException("Specified offer " + req.getOfferId() + " does not belong to application " + applicationId);
            }
        } else {
            offer = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId)
                    .orElseThrow(() -> new ReferralValidationException("No active employment offer found for application " + applicationId));
        }

        // 5. Invariant Check: Offer must be ACCEPTED
        if (offer.getStatus() != OfferStatus.ACCEPTED) {
            throw new ReferralValidationException(
                    "Cannot verify hiring outcome: Employment offer " + offer.getId() + " is in status " + offer.getStatus() + ", but must be ACCEPTED");
        }

        Integer offerVersion = offer.getVersion() != null ? offer.getVersion().intValue() : 1;

        // Check if already verified for this application and offer version
        Optional<ReferralHiringVerificationEntity> existing =
                verificationRepository.findByJobApplicationIdAndOfferIdAndOfferVersion(applicationId, offer.getId(), offerVersion);
        if (existing.isPresent()) {
            return toVerificationDto(existing.get());
        }

        // 6. Anti-Fraud & Quarantining Check
        HiringVerificationStatus verificationStatus = HiringVerificationStatus.VERIFIED;
        String notes = req.getVerificationNotes();

        if (submission.getSubmissionStatus() == ReferralStatus.UNDER_REVIEW ||
                (submission.getLifecycleStatus() != null && submission.getLifecycleStatus() == ReferralLifecycleState.REQUIRES_REVIEW)) {
            verificationStatus = HiringVerificationStatus.REJECTED;
            notes = (notes != null ? notes + " | " : "") + "Referral submission is currently quarantined under active fraud review";
        }

        Long candidateUserId = application.getUserId();
        if (candidateUserId == null && submission.getCandidateUserId() != null) {
            candidateUserId = submission.getCandidateUserId();
        }

        if (submission.getReferrerUserId() != null && candidateUserId != null &&
                Objects.equals(submission.getReferrerUserId(), candidateUserId)) {
            verificationStatus = HiringVerificationStatus.REJECTED;
            notes = (notes != null ? notes + " | " : "") + "Self-referral detected: Referrer user matches referred candidate";
        }

        // 7. Persist Verification
        ReferralHiringVerificationEntity verificationEntity = ReferralHiringVerificationEntity.builder()
                .referralSubmissionId(submission.getId())
                .jobApplicationId(application.getId())
                .candidateUserId(candidateUserId != null ? candidateUserId : 0L)
                .companyId(application.getCompanyId())
                .jobId(application.getJobId())
                .offerId(offer.getId())
                .offerVersion(offerVersion)
                .status(verificationStatus)
                .verifiedAt(LocalDateTime.now())
                .verifiedByUserId(principal != null ? principal.getId() : null)
                .decisionReason(notes != null && !notes.trim().isEmpty() ? notes : "Employment offer acceptance verified")
                .evidenceReference(req.getEvidenceReference())
                .evidenceType(req.getEvidenceType() != null ? req.getEvidenceType() : "OFFER_LETTER_ACCEPTED")
                .idempotencyKey(req.getIdempotencyKey())
                .build();

        ReferralHiringVerificationEntity savedVerification;
        try {
            savedVerification = verificationRepository.save(verificationEntity);
        } catch (DataIntegrityViolationException ex) {
            return toVerificationDto(verificationRepository
                    .findByJobApplicationIdAndOfferIdAndOfferVersion(applicationId, offer.getId(), offerVersion)
                    .orElseThrow(() -> ex));
        }

        // 8. Publish Event
        publishHiringVerifiedEvent(savedVerification);

        // 9. Downstream Reward Evaluation for OFFER_ACCEPTED (if verified)
        if (savedVerification.getStatus() == HiringVerificationStatus.VERIFIED) {
            try {
                evaluateHiringRewardMilestone(
                        applicationId,
                        HiringRewardMilestone.OFFER_ACCEPTED,
                        savedVerification.getId(),
                        null,
                        null,
                        UUID.randomUUID().toString(),
                        req.getIdempotencyKey() != null ? "REW-OA-" + req.getIdempotencyKey() : null
                );
            } catch (Exception ex) {
                log.warn("Error evaluating OFFER_ACCEPTED reward eligibility for application {}: {}", applicationId, ex.getMessage());
            }
        }

        return toVerificationDto(savedVerification);
    }

    @Override
    @Transactional
    public JoiningConfirmationDto confirmJoining(Long applicationId, ConfirmJoiningRequest request, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }
        if (request == null || request.getActualJoiningDate() == null) {
            throw new ReferralValidationException("actualJoiningDate is required");
        }

        // 1. Date Validation: Actual joining cannot be in the future
        if (request.getActualJoiningDate().isAfter(LocalDate.now())) {
            throw new ReferralValidationException(
                    "Actual joining date (" + request.getActualJoiningDate() + ") cannot be in the future. Candidate Day 1 must have occurred.");
        }

        // 2. Idempotency Check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralJoiningConfirmationEntity> cached =
                    joiningConfirmationRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                log.info("Returning cached joining confirmation for idempotencyKey: {}", request.getIdempotencyKey());
                return toJoiningDto(cached.get());
            }
        }

        // 3. Load Application
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateTenantAccess(application.getCompanyId(), principal);

        // 4. Verify Hiring Record Exists
        ReferralHiringVerificationEntity verification;
        if (request.getHiringVerificationId() != null) {
            verification = verificationRepository.findById(request.getHiringVerificationId())
                    .orElseThrow(() -> new ReferralNotFoundException("Hiring verification not found: " + request.getHiringVerificationId()));
            if (!Objects.equals(verification.getJobApplicationId(), applicationId)) {
                throw new ReferralValidationException("Hiring verification does not match application " + applicationId);
            }
        } else {
            verification = verificationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
                    applicationId, HiringVerificationStatus.VERIFIED)
                    .orElseThrow(() -> new ReferralValidationException(
                            "Cannot confirm candidate joining: Hiring outcome has not been verified for application " + applicationId));
        }

        if (verification.getStatus() != HiringVerificationStatus.VERIFIED) {
            throw new ReferralValidationException("Cannot confirm joining: Associated hiring verification is " + verification.getStatus());
        }

        // Check if existing confirmed record exists
        Optional<ReferralJoiningConfirmationEntity> existing =
                joiningConfirmationRepository.findByJobApplicationIdAndHiringVerificationId(applicationId, verification.getId());
        if (existing.isPresent() && existing.get().getStatus() == JoiningConfirmationStatus.CONFIRMED) {
            return toJoiningDto(existing.get());
        }

        // 5. Persist Joining Confirmation
        ReferralJoiningConfirmationEntity confirmationEntity = existing.orElse(
                ReferralJoiningConfirmationEntity.builder()
                        .referralSubmissionId(verification.getReferralSubmissionId())
                        .jobApplicationId(application.getId())
                        .hiringVerificationId(verification.getId())
                        .candidateUserId(verification.getCandidateUserId())
                        .companyId(application.getCompanyId())
                        .jobId(application.getJobId())
                        .build()
        );

        confirmationEntity.setActualJoiningDate(request.getActualJoiningDate());
        confirmationEntity.setConfirmationSource(
                request.getConfirmationSource() != null ? request.getConfirmationSource() : ConfirmationSource.RECRUITER_CONFIRMED);
        confirmationEntity.setStatus(JoiningConfirmationStatus.CONFIRMED);
        confirmationEntity.setConfirmedAt(LocalDateTime.now());
        confirmationEntity.setConfirmedByUserId(principal != null ? principal.getId() : 0L);
        confirmationEntity.setConfirmationNotes(request.getConfirmationNotes());
        confirmationEntity.setEvidenceReference(request.getEvidenceReference());
        confirmationEntity.setIdempotencyKey(request.getIdempotencyKey());

        ReferralJoiningConfirmationEntity savedConfirmation;
        try {
            savedConfirmation = joiningConfirmationRepository.save(confirmationEntity);
        } catch (DataIntegrityViolationException ex) {
            return toJoiningDto(joiningConfirmationRepository
                    .findByJobApplicationIdAndHiringVerificationId(applicationId, verification.getId())
                    .orElseThrow(() -> ex));
        }

        // 6. Publish Event
        publishJoiningConfirmedEvent(savedConfirmation);

        // 7. Referral Lifecycle Transition -> COMPLETED
        try {
            referralLifecycleService.executeTransition(
                    verification.getReferralSubmissionId(),
                    ExecuteTransitionRequest.builder()
                            .transitionId(ReferralTransitionId.TR_COMPLETE)
                            .reason("Candidate employment joining confirmed on " + request.getActualJoiningDate())
                            .idempotencyKey(request.getIdempotencyKey() != null ? "LC-" + request.getIdempotencyKey() : null)
                            .build(),
                    principal
            );
        } catch (Exception ex) {
            log.warn("Lifecycle transition to COMPLETED for referral {} encountered: {}",
                    verification.getReferralSubmissionId(), ex.getMessage());
        }

        // 8. Downstream Reward Evaluation for CANDIDATE_HIRED
        try {
            evaluateHiringRewardMilestone(
                    applicationId,
                    HiringRewardMilestone.CANDIDATE_HIRED,
                    verification.getId(),
                    savedConfirmation.getId(),
                    null,
                    UUID.randomUUID().toString(),
                    request.getIdempotencyKey() != null ? "REW-CH-" + request.getIdempotencyKey() : null
            );
        } catch (Exception ex) {
            log.warn("Error evaluating CANDIDATE_HIRED reward eligibility for application {}: {}", applicationId, ex.getMessage());
        }

        return toJoiningDto(savedConfirmation);
    }

    @Override
    @Transactional
    public JoiningConfirmationDto revokeJoiningConfirmation(Long confirmationId, RevokeJoiningRequest request, UserPrincipal principal) {
        if (confirmationId == null) {
            throw new ReferralValidationException("confirmationId is required");
        }
        if (request == null || request.getRevocationReason() == null || request.getRevocationReason().trim().isEmpty()) {
            throw new ReferralValidationException("revocationReason is required");
        }

        ReferralJoiningConfirmationEntity confirmation = joiningConfirmationRepository.findById(confirmationId)
                .orElseThrow(() -> new ReferralNotFoundException("Joining confirmation not found: " + confirmationId));

        validateTenantAccess(confirmation.getCompanyId(), principal);

        if (confirmation.getStatus() == JoiningConfirmationStatus.REVOKED) {
            return toJoiningDto(confirmation);
        }

        confirmation.setStatus(JoiningConfirmationStatus.REVOKED);
        confirmation.setRevokedAt(LocalDateTime.now());
        confirmation.setRevokedByUserId(principal != null ? principal.getId() : null);
        confirmation.setRevocationReason(request.getRevocationReason().trim());

        ReferralJoiningConfirmationEntity saved = joiningConfirmationRepository.save(confirmation);

        // Publish Revocation Event
        publishJoiningRevokedEvent(saved);

        // Revoke downstream CANDIDATE_HIRED reward eligibility if any
        Optional<ReferralHiringRewardEligibilityEntity> rewardOpt =
                eligibilityRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                        saved.getReferralSubmissionId(), saved.getJobApplicationId(), HiringRewardMilestone.CANDIDATE_HIRED);
        if (rewardOpt.isPresent()) {
            ReferralHiringRewardEligibilityEntity reward = rewardOpt.get();
            if (reward.getStatus() == HiringRewardEligibilityStatus.ELIGIBLE ||
                    reward.getStatus() == HiringRewardEligibilityStatus.PENDING_VALIDATION ||
                    reward.getStatus() == HiringRewardEligibilityStatus.REQUIRES_REVIEW) {
                reward.setStatus(HiringRewardEligibilityStatus.REVOKED);
                reward.setDecisionReason("Joining confirmation revoked: " + request.getRevocationReason());
                reward.setReviewNotes("Revoked by user " + (principal != null ? principal.getId() : "SYSTEM"));
                reward.setReviewedAt(LocalDateTime.now());
                reward.setReviewedByUserId(principal != null ? principal.getId() : null);
                if (creditAwardIntegrationService != null && reward.getCreditAwardReference() != null) {
                    try {
                        var reversed = creditAwardIntegrationService.reverseOrCancelCreditAward(
                                com.hyrrapp.modules.referral.credits.dto.ReverseReferralCreditAwardRequest.builder()
                                        .creditAwardReference(reward.getCreditAwardReference())
                                        .companyId(reward.getCompanyId())
                                        .reversalReasonType(com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType.RECRUITMENT_LIFECYCLE_REVERSAL)
                                        .reversalNotes("Joining confirmation revoked: " + request.getRevocationReason())
                                        .idempotencyKey("REV-JOIN-" + reward.getId())
                                        .build(),
                                null
                        );
                        reward.setCreditLifecycleState(reversed.getLifecycleState().name());
                    } catch (Exception ex) {
                        log.warn("Non-fatal warning reversing credit award {} on joining revocation: {}",
                                reward.getCreditAwardReference(), ex.getMessage());
                    }
                }
                eligibilityRepository.save(reward);
                publishDownstreamEligibilityEvent(reward);
            }
        }

        return toJoiningDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public HiringVerificationDto getVerificationByApplicationId(Long applicationId, UserPrincipal principal) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));
        validateTenantAccess(application.getCompanyId(), principal);

        ReferralHiringVerificationEntity entity = verificationRepository
                .findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(applicationId, HiringVerificationStatus.VERIFIED)
                .orElseGet(() -> verificationRepository.findByJobApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                        .findFirst()
                        .orElseThrow(() -> new ReferralNotFoundException("No hiring verification found for application: " + applicationId)));

        return toVerificationDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public JoiningConfirmationDto getJoiningConfirmationByApplicationId(Long applicationId, UserPrincipal principal) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));
        validateTenantAccess(application.getCompanyId(), principal);

        ReferralJoiningConfirmationEntity entity = joiningConfirmationRepository
                .findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(applicationId, JoiningConfirmationStatus.CONFIRMED)
                .orElseGet(() -> joiningConfirmationRepository.findByJobApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                        .findFirst()
                        .orElseThrow(() -> new ReferralNotFoundException("No joining confirmation found for application: " + applicationId)));

        return toJoiningDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HiringRewardEligibilityDto> getRewardEligibilitiesByApplicationId(Long applicationId, UserPrincipal principal) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));
        validateTenantAccess(application.getCompanyId(), principal);

        return eligibilityRepository.findByJobApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                .map(this::toEligibilityDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HiringRewardEligibilityDto> getRewardEligibilitiesBySubmissionId(Long referralSubmissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralSubmissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found: " + referralSubmissionId));
        validateTenantAccess(submission.getCompanyId(), principal);

        return eligibilityRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(referralSubmissionId).stream()
                .map(this::toEligibilityDto)
                .toList();
    }

    @Override
    @Transactional
    public HiringRewardEligibilityDto evaluateHiringRewardMilestone(
            Long applicationId,
            HiringRewardMilestone milestone,
            Long verificationId,
            Long joiningConfirmationId,
            String sourceEventId,
            String correlationId,
            String idempotencyKey) {

        if (applicationId == null || milestone == null) {
            throw new IllegalArgumentException("applicationId and milestone are required");
        }

        // 1. Idempotency Check
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            Optional<ReferralHiringRewardEligibilityEntity> existing =
                    eligibilityRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                log.info("Returning cached hiring eligibility for idempotencyKey: {}", idempotencyKey);
                return toEligibilityDto(existing.get());
            }
        }

        // 2. Load Application
        JobApplication application = jobApplicationRepository.findById(applicationId).orElse(null);
        if (application == null) {
            log.warn("JobApplication {} not found during hiring reward evaluation", applicationId);
            return null;
        }

        // 3. Resolve Authoritative Referral Linkage
        ReferralApplicationLinkageEntity linkage = linkageRepository
                .findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .orElse(null);

        if (linkage == null) {
            log.info("JobApplication {} has no authoritative referral linkage. Skipping reward.", applicationId);
            return null;
        }

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(linkage.getReferralSubmissionId()).orElse(null);
        if (submission == null) {
            log.warn("Referral submission {} not found for linkage", linkage.getReferralSubmissionId());
            return null;
        }

        // 4. Check Existing Record for This Specific Milestone
        Optional<ReferralHiringRewardEligibilityEntity> existingEligibility =
                eligibilityRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                        submission.getId(), applicationId, milestone);

        if (existingEligibility.isPresent()) {
            ReferralHiringRewardEligibilityEntity existing = existingEligibility.get();
            if (existing.getStatus() == HiringRewardEligibilityStatus.ELIGIBLE ||
                    existing.getStatus() == HiringRewardEligibilityStatus.REVOKED) {
                return toEligibilityDto(existing);
            }
        }

        // 5. Evaluate Decision
        ReferralHiringRewardEligibilityEntity entity = existingEligibility.orElse(
                ReferralHiringRewardEligibilityEntity.builder()
                        .referralSubmissionId(submission.getId())
                        .jobApplicationId(application.getId())
                        .candidateUserId(application.getUserId() != null ? application.getUserId() : 0L)
                        .companyId(application.getCompanyId())
                        .campaignId(submission.getCampaignId() != null ? submission.getCampaignId() : 0L)
                        .jobId(application.getJobId())
                        .qualifyingMilestone(milestone)
                        .hiringVerificationId(verificationId)
                        .joiningConfirmationId(joiningConfirmationId)
                        .sourceEventId(sourceEventId)
                        .correlationId(correlationId)
                        .idempotencyKey(idempotencyKey)
                        .build()
        );

        entity.setQualifyingMilestone(milestone);
        entity.setHiringVerificationId(verificationId);
        entity.setJoiningConfirmationId(joiningConfirmationId);

        evaluateEligibilityCriteria(entity, application, submission, milestone, verificationId, joiningConfirmationId);

        ReferralHiringRewardEligibilityEntity saved;
        try {
            saved = eligibilityRepository.save(entity);
        } catch (DataIntegrityViolationException ex) {
            saved = eligibilityRepository.findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
                    submission.getId(), applicationId, milestone).orElseThrow(() -> ex);
        }

        if (creditAwardIntegrationService != null
                && saved.getStatus() == HiringRewardEligibilityStatus.ELIGIBLE
                && saved.getCreditAwardReference() == null
                && submission.getReferrerUserId() != null
                && saved.getCreditRewardQuantity() != null
                && saved.getCreditRewardQuantity().compareTo(BigDecimal.ZERO) > 0) {
            try {
                RewardMilestone targetMilestone = (milestone == HiringRewardMilestone.OFFER_ACCEPTED)
                        ? RewardMilestone.OFFER_ACCEPTED
                        : RewardMilestone.CANDIDATE_HIRED;
                var awardDto = creditAwardIntegrationService.issueCreditAward(
                        com.hyrrapp.modules.referral.credits.dto.IssueReferralCreditAwardRequest.builder()
                                .companyId(saved.getCompanyId())
                                .campaignId(saved.getCampaignId())
                                .jobId(saved.getJobId())
                                .referralSubmissionId(saved.getReferralSubmissionId())
                                .referrerUserId(submission.getReferrerUserId())
                                .candidateUserId(saved.getCandidateUserId())
                                .sourceType(com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                                .sourceEligibilityType("HIRING_REWARD")
                                .sourceEligibilityId(saved.getId())
                                .qualifyingMilestone(targetMilestone)
                                .explicitCreditQuantity(saved.getCreditRewardQuantity())
                                .sourceEventId(saved.getSourceEventId())
                                .idempotencyKey("HIRING-ELIG-CRED-" + saved.getReferralSubmissionId() + "-" + milestone.name())
                                .build(),
                        null
                );
                saved.setCreditAwardReference(awardDto.getCreditAwardReference());
                saved.setCreditLifecycleState(awardDto.getLifecycleState().name());
                saved = eligibilityRepository.save(saved);
            } catch (Exception ex) {
                log.warn("Non-fatal warning issuing credit award for hiring eligibility {}: {}",
                        saved.getId(), ex.getMessage());
            }
        }

        publishDownstreamEligibilityEvent(saved);

        return toEligibilityDto(saved);
    }

    private void evaluateEligibilityCriteria(
            ReferralHiringRewardEligibilityEntity entity,
            JobApplication application,
            ReferralSubmissionEntity submission,
            HiringRewardMilestone milestone,
            Long verificationId,
            Long joiningConfirmationId) {

        // Check 1: Submission Not Cancelled/Disqualified
        if (submission.getSubmissionStatus() == ReferralStatus.DISQUALIFIED ||
                submission.getSubmissionStatus() == ReferralStatus.ARCHIVED ||
                submission.getSubmissionStatus() == ReferralStatus.EXPIRED) {
            entity.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Referral submission is in terminal ineligible status: " + submission.getSubmissionStatus());
            entity.setRewardAmount(BigDecimal.ZERO);
            return;
        }

        // Check 2: Active Fraud Quarantine
        if (submission.getSubmissionStatus() == ReferralStatus.UNDER_REVIEW ||
                (submission.getLifecycleStatus() != null && submission.getLifecycleStatus() == ReferralLifecycleState.REQUIRES_REVIEW)) {
            entity.setStatus(HiringRewardEligibilityStatus.REQUIRES_REVIEW);
            entity.setDecisionReason("Referral is under active fraud investigation / quarantine");
            entity.setRewardAmount(BigDecimal.ZERO);
            return;
        }

        // Check 3: Anti-Fraud Self-Referral Prevention
        Long candidateUserId = application.getUserId();
        if (candidateUserId == null && submission.getCandidateUserId() != null) {
            candidateUserId = submission.getCandidateUserId();
        }

        if (submission.getReferrerUserId() != null && candidateUserId != null &&
                Objects.equals(submission.getReferrerUserId(), candidateUserId)) {
            entity.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("Anti-fraud violation: Self-referral detected between referrer and candidate");
            entity.setRewardAmount(BigDecimal.ZERO);
            return;
        }

        if (submission.getReferrerUserId() != null) {
            User referrer = userRepository.findById(submission.getReferrerUserId()).orElse(null);
            if (referrer != null && referrer.getEmail() != null &&
                    submission.getCandidateEmail() != null &&
                    referrer.getEmail().trim().equalsIgnoreCase(submission.getCandidateEmail().trim())) {
                entity.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
                entity.setDecisionReason("Anti-fraud violation: Candidate email matches referrer account email");
                entity.setRewardAmount(BigDecimal.ZERO);
                return;
            }
        }

        // Check 4: Milestone Prerequisites
        if (milestone == HiringRewardMilestone.OFFER_ACCEPTED) {
            ReferralHiringVerificationEntity verif = verificationId != null
                    ? verificationRepository.findById(verificationId).orElse(null)
                    : verificationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
                            application.getId(), HiringVerificationStatus.VERIFIED).orElse(null);

            if (verif == null || verif.getStatus() != HiringVerificationStatus.VERIFIED) {
                entity.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
                entity.setDecisionReason("Hiring outcome offer acceptance has not been verified for application " + application.getId());
                entity.setRewardAmount(BigDecimal.ZERO);
                return;
            }
        } else if (milestone == HiringRewardMilestone.CANDIDATE_HIRED) {
            ReferralJoiningConfirmationEntity conf = joiningConfirmationId != null
                    ? joiningConfirmationRepository.findById(joiningConfirmationId).orElse(null)
                    : joiningConfirmationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
                            application.getId(), JoiningConfirmationStatus.CONFIRMED).orElse(null);

            if (conf == null || conf.getStatus() != JoiningConfirmationStatus.CONFIRMED) {
                entity.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
                entity.setDecisionReason("Candidate Day 1 joining has not been confirmed for application " + application.getId());
                entity.setRewardAmount(BigDecimal.ZERO);
                return;
            }
        }

        // Check 5: Bounty Rule Matching
        RewardMilestone targetMilestone = (milestone == HiringRewardMilestone.OFFER_ACCEPTED)
                ? RewardMilestone.OFFER_ACCEPTED
                : RewardMilestone.CANDIDATE_HIRED;

        List<ReferralBountyRuleEntity> rules = bountyRuleRepository.findCandidateRulesForEvaluation(
                application.getCompanyId(),
                submission.getCampaignId(),
                application.getJobId(),
                targetMilestone
        );

        if (rules.isEmpty()) {
            entity.setStatus(HiringRewardEligibilityStatus.INELIGIBLE);
            entity.setDecisionReason("No active bounty rule configured for milestone " + milestone + " in campaign " + submission.getCampaignId());
            entity.setRewardAmount(BigDecimal.ZERO);
            return;
        }

        ReferralBountyRuleEntity matchingRule = rules.get(0);
        entity.setBountyRuleId(matchingRule.getId());
        entity.setRuleVersion(matchingRule.getRuleVersion() != null ? matchingRule.getRuleVersion() : 1);
        entity.setRewardAmount(matchingRule.getBountyAmount() != null ? matchingRule.getBountyAmount() : BigDecimal.ZERO);
        entity.setCurrency(matchingRule.getCurrency() != null ? matchingRule.getCurrency() : "USD");
        entity.setRewardUnitType(matchingRule.getRewardUnitType() != null
                ? matchingRule.getRewardUnitType()
                : com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS);
        entity.setCreditRewardQuantity(matchingRule.getCreditRewardQuantity() != null
                ? matchingRule.getCreditRewardQuantity()
                : BigDecimal.ZERO);

        // Check 6: Rule Manual Review Requirement
        boolean requiresReview = false;
        if (matchingRule.getConditionsJson() != null && matchingRule.getConditionsJson().contains("\"manualReviewRequired\":true")) {
            requiresReview = true;
        }

        if (requiresReview) {
            entity.setStatus(HiringRewardEligibilityStatus.REQUIRES_REVIEW);
            entity.setDecisionReason("Bounty rule policy mandates manual review before reward qualification for milestone " + milestone);
        } else {
            entity.setStatus(HiringRewardEligibilityStatus.ELIGIBLE);
            entity.setDecisionReason("Hiring milestone " + milestone + " verified successfully under rule '" + matchingRule.getRuleName() + "' (v" + entity.getRuleVersion() + ")");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public HiringDecisionExplanationDto getHiringDecisionExplanation(Long eligibilityId, UserPrincipal principal) {
        ReferralHiringRewardEligibilityEntity eligibility = eligibilityRepository.findById(eligibilityId)
                .orElseThrow(() -> new ReferralNotFoundException("Hiring reward eligibility record not found: " + eligibilityId));

        validateTenantAccess(eligibility.getCompanyId(), principal);

        JobApplication application = jobApplicationRepository.findById(eligibility.getJobApplicationId()).orElse(null);
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(eligibility.getReferralSubmissionId()).orElse(null);

        List<ExplanationChecklistItem> checklist = new ArrayList<>();

        // 1. Attribution Linkage
        boolean hasLinkage = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(eligibility.getJobApplicationId()).isPresent();
        checklist.add(ExplanationChecklistItem.builder()
                .criterion("Authoritative Referral Attribution")
                .passed(hasLinkage)
                .details(hasLinkage ? "Application is authoritatively linked to referral #" + eligibility.getReferralSubmissionId() : "Missing authoritative linkage")
                .build());

        // 2. Offer Acceptance
        boolean offerAccepted = false;
        if (application != null) {
            Optional<JobOffer> offer = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(application.getId());
            offerAccepted = offer.isPresent() && offer.get().getStatus() == OfferStatus.ACCEPTED;
        }
        checklist.add(ExplanationChecklistItem.builder()
                .criterion("Employment Offer Accepted")
                .passed(offerAccepted)
                .details(offerAccepted ? "Candidate formally accepted employment offer" : "No accepted offer on record")
                .build());

        // 3. Hiring Outcome Verification
        boolean hiringVerified = verificationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
                eligibility.getJobApplicationId(), HiringVerificationStatus.VERIFIED).isPresent();
        checklist.add(ExplanationChecklistItem.builder()
                .criterion("Hiring Outcome Verified")
                .passed(hiringVerified)
                .details(hiringVerified ? "Recruitment outcome verified by recruiter/operations" : "Outcome not verified")
                .build());

        // 4. Joining Confirmation (if milestone == CANDIDATE_HIRED)
        if (eligibility.getQualifyingMilestone() == HiringRewardMilestone.CANDIDATE_HIRED) {
            boolean joiningConfirmed = joiningConfirmationRepository.findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
                    eligibility.getJobApplicationId(), JoiningConfirmationStatus.CONFIRMED).isPresent();
            checklist.add(ExplanationChecklistItem.builder()
                    .criterion("Day 1 Joining Confirmed")
                    .passed(joiningConfirmed)
                    .details(joiningConfirmed ? "Candidate employment Day 1 confirmed and recorded" : "Joining not confirmed")
                    .build());
        }

        // 5. Anti-Fraud Self-Referral Prevention
        boolean selfReferralPassed = true;
        if (submission != null && submission.getReferrerUserId() != null && eligibility.getCandidateUserId() != null) {
            if (Objects.equals(submission.getReferrerUserId(), eligibility.getCandidateUserId())) {
                selfReferralPassed = false;
            }
        }
        checklist.add(ExplanationChecklistItem.builder()
                .criterion("Anti-Fraud: Independent Referrer")
                .passed(selfReferralPassed)
                .details(selfReferralPassed ? "Referrer and candidate are distinct identities" : "Self-referral detected")
                .build());

        // 6. Fraud Quarantine Clearance
        boolean notQuarantined = submission != null &&
                submission.getSubmissionStatus() != ReferralStatus.UNDER_REVIEW &&
                (submission.getLifecycleStatus() == null || submission.getLifecycleStatus() != ReferralLifecycleState.REQUIRES_REVIEW);
        checklist.add(ExplanationChecklistItem.builder()
                .criterion("Fraud Quarantine Clearance")
                .passed(notQuarantined)
                .details(notQuarantined ? "Referral is clear of active fraud investigations" : "Referral is quarantined under fraud review")
                .build());

        // 7. Bounty Rule
        boolean ruleConfigured = eligibility.getBountyRuleId() != null;
        checklist.add(ExplanationChecklistItem.builder()
                .criterion("Bounty Rule Configuration")
                .passed(ruleConfigured)
                .details(ruleConfigured ? "Matching rule #" + eligibility.getBountyRuleId() + " (v" + eligibility.getRuleVersion() + ") applies" : "No matching rule configured")
                .build());

        return HiringDecisionExplanationDto.builder()
                .eligibilityId(eligibility.getId())
                .referralSubmissionId(eligibility.getReferralSubmissionId())
                .jobApplicationId(eligibility.getJobApplicationId())
                .milestone(eligibility.getQualifyingMilestone())
                .status(eligibility.getStatus())
                .rewardAmount(eligibility.getRewardAmount())
                .currency(eligibility.getCurrency())
                .summary(eligibility.getDecisionReason())
                .checklist(checklist)
                .build();
    }

    @Override
    @Transactional
    public HiringRewardEligibilityDto resolvePendingRewardEligibility(Long eligibilityId, ResolveHiringRewardRequest request, UserPrincipal principal) {
        if (eligibilityId == null) {
            throw new ReferralValidationException("eligibilityId is required");
        }
        if (request == null || request.getDecision() == null) {
            throw new ReferralValidationException("decision is required");
        }

        ReferralHiringRewardEligibilityEntity eligibility = eligibilityRepository.findById(eligibilityId)
                .orElseThrow(() -> new ReferralNotFoundException("Hiring reward eligibility record not found: " + eligibilityId));

        validateTenantAccess(eligibility.getCompanyId(), principal);

        if (request.getDecision() != HiringRewardEligibilityStatus.ELIGIBLE &&
                request.getDecision() != HiringRewardEligibilityStatus.INELIGIBLE) {
            throw new ReferralValidationException("Administrative decision must be ELIGIBLE or INELIGIBLE");
        }

        eligibility.setStatus(request.getDecision());
        eligibility.setReviewNotes(request.getResolutionNotes());
        eligibility.setReviewedByUserId(principal != null ? principal.getId() : null);
        eligibility.setReviewedAt(LocalDateTime.now());
        if (request.getDecision() == HiringRewardEligibilityStatus.INELIGIBLE) {
            eligibility.setRewardAmount(BigDecimal.ZERO);
        }

        ReferralHiringRewardEligibilityEntity saved = eligibilityRepository.save(eligibility);
        publishDownstreamEligibilityEvent(saved);

        return toEligibilityDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HiringRewardEligibilityDto> getPendingRewardEligibilities(Long companyId, Pageable pageable, UserPrincipal principal) {
        if (companyId == null) {
            companyId = TenantContextHolder.getTenantId();
        }
        if (companyId != null) {
            validateTenantAccess(companyId, principal);
            return eligibilityRepository.findByCompanyIdAndStatus(
                    companyId, HiringRewardEligibilityStatus.REQUIRES_REVIEW, pageable).map(this::toEligibilityDto);
        }
        return eligibilityRepository.findByStatus(
                HiringRewardEligibilityStatus.REQUIRES_REVIEW, pageable).map(this::toEligibilityDto);
    }

    // ─── EVENT PUBLICATION ──────────────────────────────────────────────────────

    private void publishHiringVerifiedEvent(ReferralHiringVerificationEntity entity) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("verificationId", entity.getId());
        payload.put("referralSubmissionId", entity.getReferralSubmissionId());
        payload.put("jobApplicationId", entity.getJobApplicationId());
        payload.put("candidateUserId", entity.getCandidateUserId());
        payload.put("companyId", entity.getCompanyId());
        payload.put("jobId", entity.getJobId());
        payload.put("offerId", entity.getOfferId());
        payload.put("offerVersion", entity.getOfferVersion());
        payload.put("status", entity.getStatus().name());
        payload.put("verifiedAt", entity.getVerifiedAt() != null ? entity.getVerifiedAt().toString() : null);

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.HIRING_OUTCOME_VERIFIED.name())
                .aggregateType("HIRING_VERIFICATION")
                .aggregateId(String.valueOf(entity.getId()))
                .tenantId(entity.getCompanyId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted HIRING_OUTCOME_VERIFIED event for verification {}", entity.getId());
    }

    private void publishJoiningConfirmedEvent(ReferralJoiningConfirmationEntity entity) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("confirmationId", entity.getId());
        payload.put("referralSubmissionId", entity.getReferralSubmissionId());
        payload.put("jobApplicationId", entity.getJobApplicationId());
        payload.put("hiringVerificationId", entity.getHiringVerificationId());
        payload.put("candidateUserId", entity.getCandidateUserId());
        payload.put("companyId", entity.getCompanyId());
        payload.put("jobId", entity.getJobId());
        payload.put("actualJoiningDate", entity.getActualJoiningDate() != null ? entity.getActualJoiningDate().toString() : null);
        payload.put("confirmationSource", entity.getConfirmationSource().name());
        payload.put("status", entity.getStatus().name());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.JOINING_CONFIRMED.name())
                .aggregateType("JOINING_CONFIRMATION")
                .aggregateId(String.valueOf(entity.getId()))
                .tenantId(entity.getCompanyId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted JOINING_CONFIRMED event for confirmation {}", entity.getId());
    }

    private void publishJoiningRevokedEvent(ReferralJoiningConfirmationEntity entity) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("confirmationId", entity.getId());
        payload.put("referralSubmissionId", entity.getReferralSubmissionId());
        payload.put("jobApplicationId", entity.getJobApplicationId());
        payload.put("status", entity.getStatus().name());
        payload.put("revocationReason", entity.getRevocationReason());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.JOINING_CONFIRMATION_REVOKED.name())
                .aggregateType("JOINING_CONFIRMATION")
                .aggregateId(String.valueOf(entity.getId()))
                .tenantId(entity.getCompanyId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted JOINING_CONFIRMATION_REVOKED event for confirmation {}", entity.getId());
    }

    private void publishDownstreamEligibilityEvent(ReferralHiringRewardEligibilityEntity entity) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("eligibilityId", entity.getId());
        payload.put("referralSubmissionId", entity.getReferralSubmissionId());
        payload.put("jobApplicationId", entity.getJobApplicationId());
        payload.put("candidateUserId", entity.getCandidateUserId());
        payload.put("companyId", entity.getCompanyId());
        payload.put("campaignId", entity.getCampaignId());
        payload.put("qualifyingMilestone", entity.getQualifyingMilestone() != null ? entity.getQualifyingMilestone().name() : null);
        payload.put("status", entity.getStatus().name());
        payload.put("rewardAmount", entity.getRewardAmount());
        payload.put("currency", entity.getCurrency());
        payload.put("bountyRuleId", entity.getBountyRuleId());
        payload.put("ruleVersion", entity.getRuleVersion());
        payload.put("decisionReason", entity.getDecisionReason());
        payload.put("correlationId", entity.getCorrelationId());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.HIRING_MICRO_REWARD_ELIGIBILITY_DETERMINED.name())
                .aggregateType("HIRING_REWARD_ELIGIBILITY")
                .aggregateId(String.valueOf(entity.getId()))
                .tenantId(entity.getCompanyId())
                .correlationId(entity.getCorrelationId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted downstream event HIRING_MICRO_REWARD_ELIGIBILITY_DETERMINED for eligibility {}", entity.getId());
    }

    // ─── SECURITY & MAPPERS ──────────────────────────────────────────────────────

    private void validateTenantAccess(Long companyId, UserPrincipal principal) {
        if (principal == null) return;
        boolean isAdmin = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
        if (isAdmin) return;

        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null && companyId != null && !tenantId.equals(companyId)) {
            throw new ReferralAccessDeniedException("Cross-tenant access denied to company " + companyId);
        }
    }

    private HiringVerificationDto toVerificationDto(ReferralHiringVerificationEntity e) {
        return HiringVerificationDto.builder()
                .id(e.getId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .jobApplicationId(e.getJobApplicationId())
                .candidateUserId(e.getCandidateUserId())
                .companyId(e.getCompanyId())
                .jobId(e.getJobId())
                .offerId(e.getOfferId())
                .offerVersion(e.getOfferVersion())
                .status(e.getStatus())
                .verifiedAt(e.getVerifiedAt())
                .verifiedByUserId(e.getVerifiedByUserId())
                .decisionReason(e.getDecisionReason())
                .verificationNotes(e.getDecisionReason())
                .evidenceReference(e.getEvidenceReference())
                .evidenceType(e.getEvidenceType())
                .idempotencyKey(e.getIdempotencyKey())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private JoiningConfirmationDto toJoiningDto(ReferralJoiningConfirmationEntity e) {
        return JoiningConfirmationDto.builder()
                .id(e.getId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .jobApplicationId(e.getJobApplicationId())
                .hiringVerificationId(e.getHiringVerificationId())
                .candidateUserId(e.getCandidateUserId())
                .companyId(e.getCompanyId())
                .jobId(e.getJobId())
                .actualJoiningDate(e.getActualJoiningDate())
                .confirmationSource(e.getConfirmationSource())
                .status(e.getStatus())
                .confirmedAt(e.getConfirmedAt())
                .confirmedByUserId(e.getConfirmedByUserId())
                .confirmationNotes(e.getConfirmationNotes())
                .evidenceReference(e.getEvidenceReference())
                .revokedAt(e.getRevokedAt())
                .revokedByUserId(e.getRevokedByUserId())
                .revocationReason(e.getRevocationReason())
                .idempotencyKey(e.getIdempotencyKey())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private HiringRewardEligibilityDto toEligibilityDto(ReferralHiringRewardEligibilityEntity e) {
        return HiringRewardEligibilityDto.builder()
                .id(e.getId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .jobApplicationId(e.getJobApplicationId())
                .candidateUserId(e.getCandidateUserId())
                .companyId(e.getCompanyId())
                .campaignId(e.getCampaignId())
                .jobId(e.getJobId())
                .bountyRuleId(e.getBountyRuleId())
                .ruleVersion(e.getRuleVersion())
                .qualifyingMilestone(e.getQualifyingMilestone())
                .status(e.getStatus())
                .rewardAmount(e.getRewardAmount())
                .currency(e.getCurrency())
                .rewardUnitType(e.getRewardUnitType())
                .creditRewardQuantity(e.getCreditRewardQuantity())
                .creditAwardReference(e.getCreditAwardReference())
                .creditLifecycleState(e.getCreditLifecycleState())
                .decisionReason(e.getDecisionReason())
                .hiringVerificationId(e.getHiringVerificationId())
                .joiningConfirmationId(e.getJoiningConfirmationId())
                .sourceEventId(e.getSourceEventId())
                .idempotencyKey(e.getIdempotencyKey())
                .correlationId(e.getCorrelationId())
                .reviewNotes(e.getReviewNotes())
                .reviewedByUserId(e.getReviewedByUserId())
                .reviewedAt(e.getReviewedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
