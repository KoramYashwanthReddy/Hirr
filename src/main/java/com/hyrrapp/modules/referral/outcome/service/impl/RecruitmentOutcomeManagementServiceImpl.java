package com.hyrrapp.modules.referral.outcome.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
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
import com.hyrrapp.modules.referral.outcome.service.RecruitmentOutcomeManagementService;
import com.hyrrapp.modules.referral.outcome.service.ReferralOutcomeEligibilityCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentOutcomeManagementServiceImpl implements RecruitmentOutcomeManagementService {

    private final ReferralRecruitmentOutcomeRepository outcomeRepository;
    private final ReferralEarlyTerminationRepository earlyTerminationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobOfferRepository jobOfferRepository;
    private final InterviewRepository interviewRepository;
    private final ReferralJoiningConfirmationRepository joiningConfirmationRepository;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final ApplicationLifecycleEngine applicationLifecycleEngine;
    private final ReferralOutcomeEligibilityCoordinator outcomeCoordinator;
    private final TransactionalOutboxService outboxService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public RecruitmentOutcomeDto rejectApplication(Long applicationId, RejectApplicationOutcomeRequest request, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }
        final RejectApplicationOutcomeRequest req = request != null ? request : RejectApplicationOutcomeRequest.builder()
                .reasonCategory(OutcomeReasonCategory.OTHER).build();

        // Idempotency check
        if (req.getIdempotencyKey() != null && !req.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralRecruitmentOutcomeEntity> cached = outcomeRepository.findByIdempotencyKey(req.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return toOutcomeDto(cached.get());
            }
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateTenantAccess(application.getCompanyId(), principal);
        verifyRecruiterOrAdminRole(principal);

        ApplicationStatus previousStatus = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        if (previousStatus == ApplicationStatus.REJECTED) {
            // Already rejected; look for existing outcome record
            List<ReferralRecruitmentOutcomeEntity> existing = outcomeRepository.findByJobApplicationIdOrderByEffectiveAtDesc(applicationId);
            if (!existing.isEmpty()) {
                return toOutcomeDto(existing.get(0));
            }
        } else if (previousStatus.isTerminal()) {
            throw new ReferralValidationException("Cannot reject application: Application is already in terminal state " + previousStatus);
        }

        // Execute status transition
        String actorRole = resolveActorRole(principal);
        String actorEmail = principal != null && principal.getEmail() != null ? principal.getEmail() : "system@hyrrapp.internal";
        try {
            applicationLifecycleEngine.executeTransition(
                    ApplicationTransitionCommand.builder()
                            .applicationId(applicationId)
                            .targetStatus(ApplicationStatus.REJECTED)
                            .reason(req.getRejectionReason() != null ? req.getRejectionReason() : req.getReasonCategory().name())
                            .notes(req.getNotes())
                            .actorEmail(actorEmail)
                            .actorRole(actorRole)
                            .candidateInitiated(false)
                            .build()
            );
        } catch (Exception ex) {
            log.warn("ApplicationLifecycleEngine transition to REJECTED failed: {}. Applying direct state update.", ex.getMessage());
            application.setStatus(ApplicationStatus.REJECTED);
            application.setRejectedAt(LocalDateTime.now());
            application.setRejectionReason(req.getRejectionReason());
            jobApplicationRepository.save(application);
        }

        // Resolve Authoritative Referral Linkage
        Long referralSubmissionId = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

        // Record Outcome Entity
        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .targetEntityType(OutcomeTargetEntityType.APPLICATION)
                .targetEntityId(applicationId)
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .companyId(application.getCompanyId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : 0L)
                .outcomeCategory(OutcomeCategory.RECRUITER_REJECTED)
                .previousState(previousStatus.name())
                .resultingState(ApplicationStatus.REJECTED.name())
                .outcomeSource(OutcomeSource.RECRUITER)
                .reasonCategory(req.getReasonCategory())
                .reasonDetails(req.getRejectionReason())
                .effectiveAt(LocalDateTime.now())
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .actorUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(req.getIdempotencyKey())
                .build();

        ReferralPolicyImpact impact = outcomeCoordinator.coordinateOutcomeImpact(outcome, principal);
        outcome.setReferralImpactStatus(impact);

        ReferralRecruitmentOutcomeEntity saved = outcomeRepository.save(outcome);
        publishOutcomeEvent(saved, EventType.APPLICATION_REJECTED);

        return toOutcomeDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentOutcomeDto withdrawApplication(Long applicationId, WithdrawApplicationOutcomeRequest request, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }
        final WithdrawApplicationOutcomeRequest req = request != null ? request : WithdrawApplicationOutcomeRequest.builder()
                .reasonCategory(OutcomeReasonCategory.PERSONAL_OR_HEALTH_REASONS).build();

        if (req.getIdempotencyKey() != null && !req.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralRecruitmentOutcomeEntity> cached = outcomeRepository.findByIdempotencyKey(req.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return toOutcomeDto(cached.get());
            }
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        // Validate Ownership: candidate must own application, or actor must be ADMIN
        boolean isCandidateOwner = principal != null && application.getUserId() != null && Objects.equals(application.getUserId(), principal.getId());
        boolean isAdmin = isAdmin(principal);
        if (!isCandidateOwner && !isAdmin) {
            throw new ReferralAccessDeniedException("Candidates may only withdraw their own applications");
        }

        ApplicationStatus previousStatus = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        if (previousStatus == ApplicationStatus.WITHDRAWN) {
            List<ReferralRecruitmentOutcomeEntity> existing = outcomeRepository.findByJobApplicationIdOrderByEffectiveAtDesc(applicationId);
            if (!existing.isEmpty()) {
                return toOutcomeDto(existing.get(0));
            }
        } else if (previousStatus.isTerminal()) {
            throw new ReferralValidationException("Cannot withdraw application: Application is already in terminal state " + previousStatus);
        }

        String actorEmail = principal != null && principal.getEmail() != null ? principal.getEmail() : "candidate@hyrrapp.internal";
        String actorRole = isCandidateOwner ? "CANDIDATE" : "ADMIN";
        try {
            applicationLifecycleEngine.executeTransition(
                    ApplicationTransitionCommand.builder()
                            .applicationId(applicationId)
                            .targetStatus(ApplicationStatus.WITHDRAWN)
                            .reason(req.getWithdrawalReason() != null ? req.getWithdrawalReason() : req.getReasonCategory().name())
                            .actorEmail(actorEmail)
                            .actorRole(actorRole)
                            .candidateInitiated(isCandidateOwner)
                            .build()
            );
        } catch (Exception ex) {
            log.warn("ApplicationLifecycleEngine transition to WITHDRAWN failed: {}. Applying direct state update.", ex.getMessage());
            application.setStatus(ApplicationStatus.WITHDRAWN);
            application.setWithdrawnAt(LocalDateTime.now());
            jobApplicationRepository.save(application);
        }

        Long referralSubmissionId = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .targetEntityType(OutcomeTargetEntityType.APPLICATION)
                .targetEntityId(applicationId)
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .companyId(application.getCompanyId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : 0L)
                .outcomeCategory(OutcomeCategory.CANDIDATE_WITHDREW)
                .previousState(previousStatus.name())
                .resultingState(ApplicationStatus.WITHDRAWN.name())
                .outcomeSource(isCandidateOwner ? OutcomeSource.CANDIDATE : OutcomeSource.ADMIN)
                .reasonCategory(req.getReasonCategory())
                .reasonDetails(req.getWithdrawalReason())
                .effectiveAt(LocalDateTime.now())
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .actorUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(req.getIdempotencyKey())
                .build();

        ReferralPolicyImpact impact = outcomeCoordinator.coordinateOutcomeImpact(outcome, principal);
        outcome.setReferralImpactStatus(impact);

        ReferralRecruitmentOutcomeEntity saved = outcomeRepository.save(outcome);
        publishOutcomeEvent(saved, EventType.APPLICATION_WITHDRAWN);

        return toOutcomeDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentOutcomeDto cancelInterview(Long applicationId, CancelInterviewOutcomeRequest request, UserPrincipal principal) {
        if (applicationId == null || request == null || request.getInterviewId() == null) {
            throw new ReferralValidationException("applicationId and interviewId are required");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralRecruitmentOutcomeEntity> cached = outcomeRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return toOutcomeDto(cached.get());
            }
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateTenantAccess(application.getCompanyId(), principal);

        Interview interview = interviewRepository.findById(request.getInterviewId())
                .orElseThrow(() -> new ReferralNotFoundException("Interview not found: " + request.getInterviewId()));

        if (!Objects.equals(interview.getApplicationId(), applicationId)) {
            throw new ReferralValidationException("Interview " + request.getInterviewId() + " does not belong to application " + applicationId);
        }

        InterviewStatus previousStatus = interview.getStatus();
        if (previousStatus == InterviewStatus.CANCELLED) {
            List<ReferralRecruitmentOutcomeEntity> existing = outcomeRepository.findByTargetEntityTypeAndTargetEntityIdOrderByEffectiveAtDesc(
                    OutcomeTargetEntityType.INTERVIEW, interview.getId());
            if (!existing.isEmpty()) {
                return toOutcomeDto(existing.get(0));
            }
        }

        interview.setStatus(InterviewStatus.CANCELLED);
        interviewRepository.save(interview);

        Long referralSubmissionId = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .targetEntityType(OutcomeTargetEntityType.INTERVIEW)
                .targetEntityId(interview.getId())
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .companyId(application.getCompanyId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : 0L)
                .outcomeCategory(OutcomeCategory.INTERVIEW_CANCELLED)
                .previousState(previousStatus != null ? previousStatus.name() : "SCHEDULED")
                .resultingState(InterviewStatus.CANCELLED.name())
                .outcomeSource(isCandidate(principal) ? OutcomeSource.CANDIDATE : OutcomeSource.RECRUITER)
                .reasonCategory(request.getReasonCategory() != null ? request.getReasonCategory() : OutcomeReasonCategory.OTHER)
                .reasonDetails(request.getCancellationReason())
                .effectiveAt(LocalDateTime.now())
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .actorUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        ReferralPolicyImpact impact = outcomeCoordinator.coordinateOutcomeImpact(outcome, principal);
        outcome.setReferralImpactStatus(impact);

        ReferralRecruitmentOutcomeEntity saved = outcomeRepository.save(outcome);
        publishOutcomeEvent(saved, EventType.INTERVIEW_CANCELLED);

        return toOutcomeDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentOutcomeDto recordInterviewNoShow(Long applicationId, RecordInterviewNoShowRequest request, UserPrincipal principal) {
        if (applicationId == null || request == null || request.getInterviewId() == null) {
            throw new ReferralValidationException("applicationId and interviewId are required");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralRecruitmentOutcomeEntity> cached = outcomeRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return toOutcomeDto(cached.get());
            }
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateTenantAccess(application.getCompanyId(), principal);
        verifyRecruiterOrAdminRole(principal);

        Interview interview = interviewRepository.findById(request.getInterviewId())
                .orElseThrow(() -> new ReferralNotFoundException("Interview not found: " + request.getInterviewId()));

        if (!Objects.equals(interview.getApplicationId(), applicationId)) {
            throw new ReferralValidationException("Interview " + request.getInterviewId() + " does not belong to application " + applicationId);
        }

        InterviewStatus previousStatus = interview.getStatus();
        interview.setStatus(InterviewStatus.NO_SHOW);
        interviewRepository.save(interview);

        Long referralSubmissionId = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .targetEntityType(OutcomeTargetEntityType.INTERVIEW)
                .targetEntityId(interview.getId())
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .companyId(application.getCompanyId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : 0L)
                .outcomeCategory(OutcomeCategory.INTERVIEW_NO_SHOW)
                .previousState(previousStatus != null ? previousStatus.name() : "SCHEDULED")
                .resultingState(InterviewStatus.NO_SHOW.name())
                .outcomeSource(OutcomeSource.RECRUITER)
                .reasonCategory(OutcomeReasonCategory.INTERVIEW_NO_SHOW)
                .reasonDetails(request.getNotes() != null ? request.getNotes() : "Candidate did not attend scheduled interview")
                .evidenceReference(request.getEvidenceReference())
                .effectiveAt(LocalDateTime.now())
                .verificationStatus(OutcomeVerificationStatus.REQUIRES_REVIEW)
                .actorUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        ReferralPolicyImpact impact = outcomeCoordinator.coordinateOutcomeImpact(outcome, principal);
        outcome.setReferralImpactStatus(impact);

        ReferralRecruitmentOutcomeEntity saved = outcomeRepository.save(outcome);
        publishOutcomeEvent(saved, EventType.INTERVIEW_NO_SHOW_RECORDED);

        return toOutcomeDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentOutcomeDto withdrawOffer(Long applicationId, WithdrawOfferOutcomeRequest request, UserPrincipal principal) {
        if (applicationId == null || request == null || request.getOfferId() == null) {
            throw new ReferralValidationException("applicationId and offerId are required");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralRecruitmentOutcomeEntity> cached = outcomeRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return toOutcomeDto(cached.get());
            }
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateTenantAccess(application.getCompanyId(), principal);
        verifyRecruiterOrAdminRole(principal);

        JobOffer offer = jobOfferRepository.findById(request.getOfferId())
                .orElseThrow(() -> new ReferralNotFoundException("JobOffer not found: " + request.getOfferId()));

        if (!Objects.equals(offer.getApplicationId(), applicationId)) {
            throw new ReferralValidationException("Offer " + request.getOfferId() + " does not belong to application " + applicationId);
        }

        OfferStatus previousStatus = offer.getStatus();
        offer.setStatus(OfferStatus.WITHDRAWN);
        jobOfferRepository.save(offer);

        Long referralSubmissionId = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                .map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .targetEntityType(OutcomeTargetEntityType.OFFER)
                .targetEntityId(offer.getId())
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .companyId(application.getCompanyId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : 0L)
                .outcomeCategory(OutcomeCategory.OFFER_WITHDRAWN)
                .previousState(previousStatus != null ? previousStatus.name() : "APPROVED")
                .resultingState(OfferStatus.WITHDRAWN.name())
                .outcomeSource(OutcomeSource.RECRUITER)
                .reasonCategory(request.getReasonCategory() != null ? request.getReasonCategory() : OutcomeReasonCategory.OTHER)
                .reasonDetails(request.getWithdrawalReason())
                .effectiveAt(LocalDateTime.now())
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .actorUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        ReferralPolicyImpact impact = outcomeCoordinator.coordinateOutcomeImpact(outcome, principal);
        outcome.setReferralImpactStatus(impact);

        ReferralRecruitmentOutcomeEntity saved = outcomeRepository.save(outcome);
        publishOutcomeEvent(saved, EventType.JOB_OFFER_WITHDRAWN);

        return toOutcomeDto(saved);
    }

    @Override
    @Transactional
    public List<RecruitmentOutcomeDto> cancelRecruitmentJob(Long jobId, CancelRecruitmentJobRequest request, UserPrincipal principal) {
        if (jobId == null) {
            throw new ReferralValidationException("jobId is required");
        }
        final CancelRecruitmentJobRequest req = request != null ? request : CancelRecruitmentJobRequest.builder().jobId(jobId).build();
        verifyRecruiterOrAdminRole(principal);

        int batchSize = req.getBatchSize() != null && req.getBatchSize() > 0 ? req.getBatchSize() : 50;
        Page<JobApplication> page = jobApplicationRepository.findByJobId(jobId, PageRequest.of(0, batchSize));

        List<RecruitmentOutcomeDto> outcomes = new ArrayList<>();
        for (JobApplication app : page.getContent()) {
            if (app.getStatus() != null && !app.getStatus().isTerminal()) {
                ApplicationStatus prev = app.getStatus();
                app.setStatus(ApplicationStatus.REJECTED);
                app.setRejectedAt(LocalDateTime.now());
                app.setRejectionReason(req.getCancellationReason() != null ? req.getCancellationReason() : "Position closed or cancelled");
                jobApplicationRepository.save(app);

                Long referralSubmissionId = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(app.getId())
                        .map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

                ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                        .targetEntityType(OutcomeTargetEntityType.JOB)
                        .targetEntityId(jobId)
                        .jobApplicationId(app.getId())
                        .referralSubmissionId(referralSubmissionId)
                        .companyId(app.getCompanyId())
                        .candidateUserId(app.getUserId() != null ? app.getUserId() : 0L)
                        .outcomeCategory(OutcomeCategory.JOB_CANCELLED)
                        .previousState(prev.name())
                        .resultingState(ApplicationStatus.REJECTED.name())
                        .outcomeSource(OutcomeSource.RECRUITER)
                        .reasonCategory(OutcomeReasonCategory.POSITION_CLOSED_OR_CANCELLED)
                        .reasonDetails(req.getCancellationReason())
                        .effectiveAt(LocalDateTime.now())
                        .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                        .actorUserId(principal != null ? principal.getId() : null)
                        .idempotencyKey(req.getIdempotencyKey() != null ? req.getIdempotencyKey() + "-" + app.getId() : null)
                        .build();

                ReferralPolicyImpact impact = outcomeCoordinator.coordinateOutcomeImpact(outcome, principal);
                outcome.setReferralImpactStatus(impact);

                ReferralRecruitmentOutcomeEntity saved = outcomeRepository.save(outcome);
                outcomes.add(toOutcomeDto(saved));
            }
        }

        // Publish job cancelled event
        publishJobCancelledEvent(jobId, outcomes.size(), req.getCancellationReason(), principal);

        return outcomes;
    }

    @Override
    @Transactional
    public EarlyTerminationDto recordEarlyTermination(RecordEarlyTerminationRequest request, UserPrincipal principal) {
        if (request == null || request.getJoiningConfirmationId() == null || request.getTerminationDate() == null) {
            throw new ReferralValidationException("joiningConfirmationId and terminationDate are required");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralEarlyTerminationEntity> cached = earlyTerminationRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return toEarlyTerminationDto(cached.get());
            }
        }

        ReferralJoiningConfirmationEntity joining = joiningConfirmationRepository.findById(request.getJoiningConfirmationId())
                .orElseThrow(() -> new ReferralNotFoundException("Joining confirmation not found: " + request.getJoiningConfirmationId()));

        validateTenantAccess(joining.getCompanyId(), principal);
        verifyRecruiterOrAdminRole(principal);

        if (joining.getStatus() != JoiningConfirmationStatus.CONFIRMED) {
            throw new ReferralValidationException("Cannot record early termination: Joining confirmation is in status " + joining.getStatus());
        }

        if (request.getTerminationDate().isBefore(joining.getActualJoiningDate())) {
            throw new ReferralValidationException("Termination date (" + request.getTerminationDate() +
                    ") cannot be before confirmed joining date (" + joining.getActualJoiningDate() + ")");
        }

        int daysEmployed = (int) ChronoUnit.DAYS.between(joining.getActualJoiningDate(), request.getTerminationDate());

        boolean retentionMet = daysEmployed >= 90;

        ReferralEarlyTerminationEntity termination = ReferralEarlyTerminationEntity.builder()
                .jobApplicationId(joining.getJobApplicationId())
                .referralSubmissionId(joining.getReferralSubmissionId())
                .joiningConfirmationId(joining.getId())
                .companyId(joining.getCompanyId())
                .candidateUserId(joining.getCandidateUserId())
                .joiningDate(joining.getActualJoiningDate())
                .terminationDate(request.getTerminationDate())
                .daysEmployed(daysEmployed)
                .requiredRetentionDays(90)
                .retentionPeriodMet(retentionMet)
                .terminationReasonCategory(request.getTerminationReasonCategory() != null ? request.getTerminationReasonCategory() : "EARLY_RESIGNATION")
                .terminationDetails(request.getTerminationDetails())
                .evidenceReference(request.getEvidenceReference())
                .verificationStatus(retentionMet ? OutcomeVerificationStatus.VERIFIED : OutcomeVerificationStatus.REQUIRES_REVIEW)
                .reportedByUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        ReferralPolicyImpact impact = outcomeCoordinator.coordinateEarlyTerminationImpact(termination, principal);
        termination.setRewardPolicyImpact(impact);

        ReferralEarlyTerminationEntity savedTermination = earlyTerminationRepository.save(termination);

        // Record overarching recruitment outcome entry for audit
        ReferralRecruitmentOutcomeEntity outcome = ReferralRecruitmentOutcomeEntity.builder()
                .targetEntityType(OutcomeTargetEntityType.JOINING)
                .targetEntityId(joining.getId())
                .jobApplicationId(joining.getJobApplicationId())
                .referralSubmissionId(joining.getReferralSubmissionId())
                .companyId(joining.getCompanyId())
                .candidateUserId(joining.getCandidateUserId())
                .outcomeCategory(OutcomeCategory.EMPLOYMENT_EARLY_TERMINATION)
                .previousState("CONFIRMED")
                .resultingState("TERMINATED_EARLY")
                .outcomeSource(OutcomeSource.RECRUITER)
                .reasonCategory(OutcomeReasonCategory.EARLY_RESIGNATION)
                .reasonDetails(request.getTerminationDetails())
                .effectiveAt(LocalDateTime.now())
                .verificationStatus(retentionMet ? OutcomeVerificationStatus.VERIFIED : OutcomeVerificationStatus.REQUIRES_REVIEW)
                .referralImpactStatus(impact)
                .actorUserId(principal != null ? principal.getId() : null)
                .idempotencyKey(request.getIdempotencyKey() != null ? "OUT-" + request.getIdempotencyKey() : null)
                .build();

        ReferralRecruitmentOutcomeEntity savedOutcome = outcomeRepository.save(outcome);
        publishOutcomeEvent(savedOutcome != null ? savedOutcome : outcome, EventType.EMPLOYMENT_EARLY_TERMINATION_RECORDED);

        return toEarlyTerminationDto(savedTermination);
    }

    @Override
    @Transactional
    public EarlyTerminationDto resolveEarlyTermination(Long earlyTerminationId, ResolveEarlyTerminationRequest request, UserPrincipal principal) {
        if (earlyTerminationId == null || request == null || request.getDecision() == null) {
            throw new ReferralValidationException("earlyTerminationId and decision are required");
        }

        ReferralEarlyTerminationEntity termination = earlyTerminationRepository.findById(earlyTerminationId)
                .orElseThrow(() -> new ReferralNotFoundException("Early termination record not found: " + earlyTerminationId));

        validateTenantAccess(termination.getCompanyId(), principal);
        verifyAdminRole(principal);

        termination.setVerificationStatus(request.getDecision());
        if (request.getPolicyImpact() != null) {
            termination.setRewardPolicyImpact(request.getPolicyImpact());
        }
        termination.setReviewNotes(request.getReviewNotes());
        termination.setReviewedByUserId(principal != null ? principal.getId() : null);
        termination.setReviewedAt(LocalDateTime.now());

        ReferralEarlyTerminationEntity saved = earlyTerminationRepository.save(termination);

        // Publish correction or outcome update
        publishOutcomeEvent(
                ReferralRecruitmentOutcomeEntity.builder()
                        .targetEntityType(OutcomeTargetEntityType.JOINING)
                        .targetEntityId(saved.getJoiningConfirmationId())
                        .jobApplicationId(saved.getJobApplicationId())
                        .referralSubmissionId(saved.getReferralSubmissionId())
                        .companyId(saved.getCompanyId())
                        .candidateUserId(saved.getCandidateUserId())
                        .outcomeCategory(OutcomeCategory.OUTCOME_CORRECTION)
                        .previousState("REQUIRES_REVIEW")
                        .resultingState(saved.getVerificationStatus().name())
                        .reasonCategory(OutcomeReasonCategory.ADMINISTRATIVE_CORRECTION)
                        .reasonDetails(request.getReviewNotes())
                        .referralImpactStatus(saved.getRewardPolicyImpact())
                        .actorUserId(principal != null ? principal.getId() : null)
                        .build(),
                EventType.RECRUITMENT_OUTCOME_CORRECTED
        );

        return toEarlyTerminationDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentOutcomeDto> getOutcomesByApplicationId(Long applicationId, UserPrincipal principal) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));
        validateTenantAccess(application.getCompanyId(), principal);

        return outcomeRepository.findByJobApplicationIdOrderByEffectiveAtDesc(applicationId).stream()
                .map(this::toOutcomeDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentOutcomeDto> getOutcomesBySubmissionId(Long referralSubmissionId, UserPrincipal principal) {
        return outcomeRepository.findByReferralSubmissionIdOrderByEffectiveAtDesc(referralSubmissionId).stream()
                .filter(o -> {
                    try {
                        validateTenantAccess(o.getCompanyId(), principal);
                        return true;
                    } catch (Exception ex) {
                        return false;
                    }
                })
                .map(this::toOutcomeDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralOutcomePolicyExplanationDto getPolicyExplanation(Long outcomeId, UserPrincipal principal) {
        ReferralRecruitmentOutcomeEntity outcome = outcomeRepository.findById(outcomeId)
                .orElseThrow(() -> new ReferralNotFoundException("Recruitment outcome not found: " + outcomeId));

        validateTenantAccess(outcome.getCompanyId(), principal);

        List<ReferralOutcomePolicyExplanationDto.OutcomeImpactChecklistItem> checklist = new ArrayList<>();

        // 1. Attribution Linkage
        boolean hasAttribution = outcome.getReferralSubmissionId() != null;
        checklist.add(ReferralOutcomePolicyExplanationDto.OutcomeImpactChecklistItem.builder()
                .policyRule("Authoritative Referral Attribution Link")
                .evaluated(true)
                .resultDetails(hasAttribution ? "Application linked to referral submission #" + outcome.getReferralSubmissionId() : "Direct application / unreferred")
                .build());

        // 2. Completed Milestones Preservation
        checklist.add(ReferralOutcomePolicyExplanationDto.OutcomeImpactChecklistItem.builder()
                .policyRule("Historical Milestone Preservation")
                .evaluated(true)
                .resultDetails("Previously earned milestones (e.g. interview evaluations) remain historically intact and auditable")
                .build());

        // 3. State Machine Transition Rule
        checklist.add(ReferralOutcomePolicyExplanationDto.OutcomeImpactChecklistItem.builder()
                .policyRule("Referral Lifecycle Transition Integrity")
                .evaluated(true)
                .resultDetails("Coordinated via Module 31 state machine (" + outcome.getReferralImpactStatus() + ")")
                .build());

        // 4. Financial Clawback Invariant
        checklist.add(ReferralOutcomePolicyExplanationDto.OutcomeImpactChecklistItem.builder()
                .policyRule("Financial Clawback Invariant")
                .evaluated(true)
                .resultDetails("No automatic clawback executed; review requested through authorized compliance workflows")
                .build());

        return ReferralOutcomePolicyExplanationDto.builder()
                .outcomeId(outcome.getId())
                .jobApplicationId(outcome.getJobApplicationId())
                .referralSubmissionId(outcome.getReferralSubmissionId())
                .outcomeCategory(outcome.getOutcomeCategory())
                .policyImpact(outcome.getReferralImpactStatus())
                .rationale("Outcome policy impact: " + outcome.getReferralImpactStatus() + " (" + outcome.getReasonCategory() + ")")
                .checklist(checklist)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EarlyTerminationDto> listPendingEarlyTerminations(Long companyId, Pageable pageable, UserPrincipal principal) {
        if (companyId == null) {
            companyId = TenantContextHolder.getTenantId();
        }
        if (companyId != null) {
            validateTenantAccess(companyId, principal);
            return earlyTerminationRepository.findByCompanyIdAndVerificationStatus(
                    companyId, OutcomeVerificationStatus.REQUIRES_REVIEW, pageable).map(this::toEarlyTerminationDto);
        }
        return earlyTerminationRepository.findByVerificationStatus(
                OutcomeVerificationStatus.REQUIRES_REVIEW, pageable).map(this::toEarlyTerminationDto);
    }

    // ─── EVENT PUBLICATION ──────────────────────────────────────────────────────

    private void publishOutcomeEvent(ReferralRecruitmentOutcomeEntity entity, EventType eventType) {
        if (outboxService == null || entity == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("outcomeId", entity.getId());
        payload.put("targetEntityType", entity.getTargetEntityType() != null ? entity.getTargetEntityType().name() : null);
        payload.put("targetEntityId", entity.getTargetEntityId());
        payload.put("jobApplicationId", entity.getJobApplicationId());
        payload.put("referralSubmissionId", entity.getReferralSubmissionId());
        payload.put("companyId", entity.getCompanyId());
        payload.put("candidateUserId", entity.getCandidateUserId());
        payload.put("outcomeCategory", entity.getOutcomeCategory() != null ? entity.getOutcomeCategory().name() : null);
        payload.put("previousState", entity.getPreviousState());
        payload.put("resultingState", entity.getResultingState());
        payload.put("outcomeSource", entity.getOutcomeSource() != null ? entity.getOutcomeSource().name() : null);
        payload.put("reasonCategory", entity.getReasonCategory() != null ? entity.getReasonCategory().name() : null);
        payload.put("reasonDetails", entity.getReasonDetails());
        payload.put("referralImpactStatus", entity.getReferralImpactStatus() != null ? entity.getReferralImpactStatus().name() : ReferralPolicyImpact.NONE.name());

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType.name())
                .aggregateType("RECRUITMENT_OUTCOME")
                .aggregateId(String.valueOf(entity.getId()))
                .tenantId(entity.getCompanyId())
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted {} event for recruitment outcome {}", eventType, entity.getId());
    }

    private void publishJobCancelledEvent(Long jobId, int affectedCount, String reason, UserPrincipal principal) {
        if (outboxService == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("jobId", jobId);
        payload.put("affectedApplicationsCount", affectedCount);
        payload.put("cancellationReason", reason);
        payload.put("cancelledByUserId", principal != null ? principal.getId() : null);

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.JOB_RECRUITMENT_CANCELLED.name())
                .aggregateType("JOB")
                .aggregateId(String.valueOf(jobId))
                .occurredAt(Instant.now())
                .payload(payload)
                .build();

        outboxService.recordEnvelope(envelope);
        log.info("Emitted JOB_RECRUITMENT_CANCELLED for job {} (affected applications: {})", jobId, affectedCount);
    }

    // ─── SECURITY & MAPPERS ──────────────────────────────────────────────────────

    private void validateTenantAccess(Long companyId, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;

        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null && companyId != null && !tenantId.equals(companyId)) {
            throw new ReferralAccessDeniedException("Cross-tenant access denied to company " + companyId);
        }
    }

    private boolean isAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isCandidate(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_CANDIDATE"));
    }

    private void verifyRecruiterOrAdminRole(UserPrincipal principal) {
        if (principal == null) return;
        boolean authorized = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN") ||
                        a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_COMPANY_OWNER"));
        if (!authorized) {
            throw new ReferralAccessDeniedException("Only recruiters or company administrators may execute this recruitment outcome");
        }
    }

    private void verifyAdminRole(UserPrincipal principal) {
        if (!isAdmin(principal)) {
            throw new ReferralAccessDeniedException("Administrator role required to resolve early termination policy reviews");
        }
    }

    private String resolveActorRole(UserPrincipal principal) {
        if (principal == null) return "SYSTEM";
        if (isAdmin(principal)) return "ADMIN";
        if (principal.getAuthorities() != null) {
            for (GrantedAuthority ga : principal.getAuthorities()) {
                String auth = ga.getAuthority();
                if (auth.startsWith("ROLE_")) {
                    return auth.substring(5);
                }
            }
        }
        return "RECRUITER";
    }

    private RecruitmentOutcomeDto toOutcomeDto(ReferralRecruitmentOutcomeEntity e) {
        return RecruitmentOutcomeDto.builder()
                .id(e.getId())
                .targetEntityType(e.getTargetEntityType())
                .targetEntityId(e.getTargetEntityId())
                .jobApplicationId(e.getJobApplicationId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .companyId(e.getCompanyId())
                .candidateUserId(e.getCandidateUserId())
                .outcomeCategory(e.getOutcomeCategory())
                .previousState(e.getPreviousState())
                .resultingState(e.getResultingState())
                .outcomeSource(e.getOutcomeSource())
                .reasonCategory(e.getReasonCategory())
                .reasonDetails(e.getReasonDetails())
                .policyVersion(e.getPolicyVersion())
                .effectiveAt(e.getEffectiveAt())
                .verificationStatus(e.getVerificationStatus())
                .evidenceReference(e.getEvidenceReference())
                .referralImpactStatus(e.getReferralImpactStatus())
                .actorUserId(e.getActorUserId())
                .isCorrection(e.getIsCorrection())
                .correctedOutcomeId(e.getCorrectedOutcomeId())
                .idempotencyKey(e.getIdempotencyKey())
                .correlationId(e.getCorrelationId())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private EarlyTerminationDto toEarlyTerminationDto(ReferralEarlyTerminationEntity e) {
        return EarlyTerminationDto.builder()
                .id(e.getId())
                .jobApplicationId(e.getJobApplicationId())
                .referralSubmissionId(e.getReferralSubmissionId())
                .joiningConfirmationId(e.getJoiningConfirmationId())
                .companyId(e.getCompanyId())
                .candidateUserId(e.getCandidateUserId())
                .joiningDate(e.getJoiningDate())
                .terminationDate(e.getTerminationDate())
                .daysEmployed(e.getDaysEmployed())
                .requiredRetentionDays(e.getRequiredRetentionDays())
                .retentionPeriodMet(e.getRetentionPeriodMet())
                .terminationReasonCategory(e.getTerminationReasonCategory())
                .terminationDetails(e.getTerminationDetails())
                .evidenceReference(e.getEvidenceReference())
                .verificationStatus(e.getVerificationStatus())
                .rewardPolicyImpact(e.getRewardPolicyImpact())
                .reportedByUserId(e.getReportedByUserId())
                .reviewedByUserId(e.getReviewedByUserId())
                .reviewedAt(e.getReviewedAt())
                .reviewNotes(e.getReviewNotes())
                .idempotencyKey(e.getIdempotencyKey())
                .correlationId(e.getCorrelationId())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

