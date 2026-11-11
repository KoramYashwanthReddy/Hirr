package com.hyrrapp.modules.referral.linking.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
import com.hyrrapp.modules.referral.entity.ReferralAttributionEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.linking.dto.*;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageConflictEntity;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageHistoryEntity;
import com.hyrrapp.modules.referral.linking.model.*;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageConflictRepository;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageHistoryRepository;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
import com.hyrrapp.modules.referral.repository.ReferralAttributionRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralApplicationLinkingServiceImpl implements ReferralApplicationLinkingService {

    private final ReferralApplicationLinkageRepository linkageRepository;
    private final ReferralApplicationLinkageConflictRepository conflictRepository;
    private final ReferralApplicationLinkageHistoryRepository historyRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralAttributionRepository attributionRepository;
    private final ObjectProvider<ReferralResumeCompletenessService> completenessServiceProvider;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public LinkageValidationResultDto validateLinkage(Long referralSubmissionId, Long jobApplicationId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralSubmissionId).orElse(null);
        if (submission == null) {
            return LinkageValidationResultDto.builder()
                    .valid(false)
                    .validationCode(LinkageValidationCode.REFERRAL_NOT_FOUND)
                    .validationMessage("Referral submission not found with ID: " + referralSubmissionId)
                    .build();
        }

        JobApplication application = jobApplicationRepository.findById(jobApplicationId).orElse(null);
        if (application == null) {
            return LinkageValidationResultDto.builder()
                    .valid(false)
                    .validationCode(LinkageValidationCode.APPLICATION_NOT_FOUND)
                    .validationMessage("Job application not found with ID: " + jobApplicationId)
                    .build();
        }

        // Verify Actor Permission
        verifyLinkageAccess(submission, application, principal);

        // Rule 1: Candidate consistency
        boolean candidateMatches = false;
        if (submission.getCandidateUserId() != null && application.getUserId() != null) {
            candidateMatches = submission.getCandidateUserId().equals(application.getUserId());
        } else if (submission.getCandidateEmail() != null && application.getCandidateEmailSnapshot() != null) {
            candidateMatches = submission.getCandidateEmail().trim().equalsIgnoreCase(application.getCandidateEmailSnapshot().trim());
        }

        if (!candidateMatches) {
            return LinkageValidationResultDto.builder()
                    .valid(false)
                    .validationCode(LinkageValidationCode.CANDIDATE_MISMATCH)
                    .validationMessage("Candidate mismatch: Application belongs to a different candidate than the referral")
                    .build();
        }

        // Rule 2: Job consistency
        if (!Objects.equals(submission.getJobId(), application.getJobId())) {
            return LinkageValidationResultDto.builder()
                    .valid(false)
                    .validationCode(LinkageValidationCode.JOB_MISMATCH)
                    .validationMessage("Job mismatch: Referral is for job #" + submission.getJobId() + " but application is for job #" + application.getJobId())
                    .build();
        }

        // Rule 3: Company consistency
        if (!Objects.equals(submission.getCompanyId(), application.getCompanyId())) {
            return LinkageValidationResultDto.builder()
                    .valid(false)
                    .validationCode(LinkageValidationCode.COMPANY_MISMATCH)
                    .validationMessage("Company mismatch: Referral belongs to company #" + submission.getCompanyId() + " but application is for company #" + application.getCompanyId())
                    .build();
        }

        // Rule 4: Module 29 Eligibility Gate Verification
        ReferralResumeCompletenessService completenessService = completenessServiceProvider.getIfAvailable();
        if (completenessService != null) {
            try {
                ResumeCompletenessValidationDto completeness = completenessService.getCurrentValidation(referralSubmissionId, principal);
                if (completeness != null) {
                    if (completeness.getEligibilityStatus() == CompletenessEligibilityStatus.INELIGIBLE) {
                        return LinkageValidationResultDto.builder()
                                .valid(false)
                                .validationCode(LinkageValidationCode.RESUME_ELIGIBILITY_GATE_UNMET)
                                .validationMessage("Resume completeness validation failed: Required fields missing to satisfy referral eligibility gate")
                                .build();
                    }
                    if (Boolean.TRUE.equals(completeness.getIsStale())) {
                        return LinkageValidationResultDto.builder()
                                .valid(false)
                                .validationCode(LinkageValidationCode.RESUME_STALE)
                                .validationMessage("Resume completeness validation is stale. Re-validation required.")
                                .build();
                    }
                }
            } catch (Exception ex) {
                log.debug("Resume completeness check skipped or not strictly required for validation: {}", ex.getMessage());
            }
        }

        // Rule 5: Existing authoritative attribution check
        Optional<ReferralApplicationLinkageEntity> existingLinkageOpt =
                linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(jobApplicationId);

        if (existingLinkageOpt.isPresent()) {
            ReferralApplicationLinkageEntity existing = existingLinkageOpt.get();
            if (Objects.equals(existing.getReferralSubmissionId(), referralSubmissionId)) {
                return LinkageValidationResultDto.builder()
                        .valid(true)
                        .validationCode(LinkageValidationCode.ALREADY_LINKED)
                        .validationMessage("Application is already authoritatively linked to this referral")
                        .existingLinkage(mapToLinkageDto(existing, application, submission))
                        .build();
            } else {
                return LinkageValidationResultDto.builder()
                        .valid(false)
                        .validationCode(LinkageValidationCode.EXISTING_ATTRIBUTION_CONFLICT)
                        .validationMessage("Application already has an authoritative referral attribution (Linkage #" + existing.getLinkageReference() + "). Conflicting claim detected.")
                        .existingLinkage(mapToLinkageDto(existing, application, null))
                        .build();
            }
        }

        return LinkageValidationResultDto.builder()
                .valid(true)
                .validationCode(LinkageValidationCode.VALID)
                .validationMessage("Linkage validation succeeded. All criteria satisfied.")
                .build();
    }

    @Override
    @Transactional
    public ReferralApplicationLinkageDto linkReferralToApplication(LinkReferralApplicationRequest request, UserPrincipal principal) {
        Long submissionId = request.getReferralSubmissionId();
        Long applicationId = request.getJobApplicationId();

        LinkageValidationResultDto validation = validateLinkage(submissionId, applicationId, principal);

        if (validation.getValidationCode() == LinkageValidationCode.ALREADY_LINKED) {
            log.info("Application {} already linked to referral {}. Returning existing linkage.", applicationId, submissionId);
            return validation.getExistingLinkage();
        }

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found: " + submissionId));

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("Job application not found: " + applicationId));

        // If there is an existing authoritative attribution conflict:
        if (validation.getValidationCode() == LinkageValidationCode.EXISTING_ATTRIBUTION_CONFLICT) {
            ReferralApplicationLinkageEntity existing = linkageRepository
                    .findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId)
                    .orElse(null);

            ReferralApplicationLinkageConflictEntity conflict = recordConflict(
                    applicationId,
                    existing != null ? existing.getId() : null,
                    submissionId,
                    application.getCompanyId(),
                    LinkageConflictType.EXISTING_AUTHORITATIVE_ATTRIBUTION,
                    "Application already has authoritative attribution. Competing referral ID: " + submissionId
            );

            log.warn("Recorded attribution conflict {} for application {} [existingLinkage={}, competingSubmission={}]",
                    conflict.getConflictReference(), applicationId, existing != null ? existing.getId() : null, submissionId);

            throw new IllegalStateException("Attribution conflict: Application already has an authoritative referral link. Conflict recorded: " + conflict.getConflictReference());
        }

        if (!validation.isValid()) {
            throw new IllegalArgumentException("Linkage validation failed: " + validation.getValidationMessage() + " (" + validation.getValidationCode() + ")");
        }

        // Establish the authoritative linkage
        String linkageRef = "LNK-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        // Check if there is an existing attribution from Module 16
        Long attributionId = null;
        Optional<ReferralAttributionEntity> attrOpt = attributionRepository.findByJobApplicationId(applicationId);
        if (attrOpt.isPresent()) {
            attributionId = attrOpt.get().getId();
        }

        // Check Module 29 validation ID if available
        Long validationId = null;
        ReferralResumeCompletenessService completenessService = completenessServiceProvider.getIfAvailable();
        if (completenessService != null) {
            try {
                ResumeCompletenessValidationDto completeness = completenessService.getCurrentValidation(submissionId, principal);
                if (completeness != null) {
                    validationId = completeness.getId();
                }
            } catch (Exception ignored) {}
        }

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .linkageReference(linkageRef)
                .referralSubmissionId(submissionId)
                .jobApplicationId(applicationId)
                .companyId(application.getCompanyId())
                .jobId(application.getJobId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : submission.getCandidateUserId())
                .referrerUserId(submission.getReferrerUserId())
                .campaignId(submission.getCampaignId())
                .attributionId(attributionId)
                .resumeDocumentId(request.getResumeDocumentId() != null ? request.getResumeDocumentId() : application.getResumeDocumentId())
                .resumeCompletenessValidationId(validationId)
                .linkageStatus(LinkageStatus.LINKED)
                .attributionSource(request.getAttributionSource() != null ? request.getAttributionSource() : LinkageAttributionSource.REFERRAL_SUBMISSION)
                .attributionTimestamp(LocalDateTime.now())
                .isAuthoritative(true)
                .metadata(request.getNotes())
                .createdByUserId(principal != null ? principal.getId() : null)
                .build();

        ReferralApplicationLinkageEntity savedLinkage = linkageRepository.save(linkage);

        // Update referral submission with job application ID
        submission.setJobApplicationId(applicationId);
        referralSubmissionRepository.save(submission);

        // Record history
        recordHistory(savedLinkage.getId(), "CREATED", null, "LINKED", "Referral linked to job application", principal);

        log.info("Authoritatively linked referral {} to job application {} [reference={}]",
                submissionId, applicationId, savedLinkage.getLinkageReference());

        return mapToLinkageDto(savedLinkage, application, submission);
    }

    @Override
    @Transactional
    public ReferralApplicationLinkageDto linkOnApplicationSubmission(Long jobApplicationId, Long candidateUserId, Long companyId, Long jobId, String referralToken) {
        if (jobApplicationId == null || candidateUserId == null || companyId == null || jobId == null) {
            return null;
        }

        // 1. Check if application already has an authoritative linkage
        Optional<ReferralApplicationLinkageEntity> existing = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(jobApplicationId);
        if (existing.isPresent()) {
            return mapToLinkageDto(existing.get(), null, null);
        }

        // 2. Look for matching active referral submission for candidate + company + job
        Optional<ReferralSubmissionEntity> submissionOpt = referralSubmissionRepository
                .findByCompanyIdAndCandidateUserIdAndJobId(companyId, candidateUserId, jobId);

        if (submissionOpt.isEmpty()) {
            // Check by candidate email if email exists on user
            JobApplication app = jobApplicationRepository.findById(jobApplicationId).orElse(null);
            if (app != null && app.getCandidateEmailSnapshot() != null) {
                submissionOpt = referralSubmissionRepository.findByCompanyIdAndCandidateEmailAndJobId(companyId, app.getCandidateEmailSnapshot().trim().toLowerCase(), jobId);
            }
        }

        if (submissionOpt.isEmpty()) {
            log.debug("No matching referral submission found for candidate {} on job {} (direct application)", candidateUserId, jobId);
            return null;
        }

        ReferralSubmissionEntity submission = submissionOpt.get();

        LinkReferralApplicationRequest req = LinkReferralApplicationRequest.builder()
                .referralSubmissionId(submission.getId())
                .jobApplicationId(jobApplicationId)
                .attributionSource(LinkageAttributionSource.APPLICATION_SUBMISSION)
                .notes("Auto-linked upon candidate job application submission")
                .build();

        try {
            return linkReferralToApplication(req, null);
        } catch (Exception ex) {
            log.warn("Could not auto-link referral {} to application {}: {}", submission.getId(), jobApplicationId, ex.getMessage());
            return null;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationAttributionSummaryDto getApplicationAttribution(Long jobApplicationId, UserPrincipal principal) {
        JobApplication application = jobApplicationRepository.findById(jobApplicationId)
                .orElseThrow(() -> new ReferralNotFoundException("Job application not found: " + jobApplicationId));

        verifyApplicationReadAccess(application, principal);

        Optional<ReferralApplicationLinkageEntity> linkageOpt =
                linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(jobApplicationId);

        List<ReferralApplicationLinkageConflictEntity> pendingConflicts =
                conflictRepository.findByJobApplicationId(jobApplicationId).stream()
                        .filter(c -> c.getConflictStatus() == LinkageConflictStatus.PENDING_REVIEW)
                        .toList();

        boolean canResolve = isRecruiterOrAdmin(principal);

        if (linkageOpt.isEmpty()) {
            return ApplicationAttributionSummaryDto.builder()
                    .applicationId(jobApplicationId)
                    .hasReferral(false)
                    .isAuthoritative(false)
                    .hasPendingConflict(!pendingConflicts.isEmpty())
                    .conflictSummary(!pendingConflicts.isEmpty() ? pendingConflicts.size() + " pending attribution conflicts" : null)
                    .canResolveConflict(canResolve)
                    .build();
        }

        ReferralApplicationLinkageEntity linkage = linkageOpt.get();
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(linkage.getReferralSubmissionId()).orElse(null);

        return ApplicationAttributionSummaryDto.builder()
                .applicationId(jobApplicationId)
                .hasReferral(true)
                .isAuthoritative(Boolean.TRUE.equals(linkage.getIsAuthoritative()))
                .linkage(mapToLinkageDto(linkage, application, submission))
                .attributionSource(linkage.getAttributionSource())
                .hasPendingConflict(!pendingConflicts.isEmpty())
                .conflictSummary(!pendingConflicts.isEmpty() ? pendingConflicts.size() + " pending attribution conflicts" : null)
                .canResolveConflict(canResolve)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralApplicationLinkageDto> getReferralApplications(Long referralSubmissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralSubmissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found: " + referralSubmissionId));

        verifySubmissionReadAccess(submission, principal);

        List<ReferralApplicationLinkageEntity> linkages = linkageRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(referralSubmissionId);
        List<ReferralApplicationLinkageDto> dtoList = new ArrayList<>();

        for (ReferralApplicationLinkageEntity l : linkages) {
            JobApplication app = jobApplicationRepository.findById(l.getJobApplicationId()).orElse(null);
            dtoList.add(mapToLinkageDto(l, app, submission));
        }

        return dtoList;
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralApplicationLinkageDto getLinkageByReference(String linkageReference, UserPrincipal principal) {
        ReferralApplicationLinkageEntity linkage = linkageRepository.findByLinkageReference(linkageReference)
                .orElseThrow(() -> new ReferralNotFoundException("Linkage record not found: " + linkageReference));

        JobApplication app = jobApplicationRepository.findById(linkage.getJobApplicationId()).orElse(null);
        ReferralSubmissionEntity sub = referralSubmissionRepository.findById(linkage.getReferralSubmissionId()).orElse(null);

        if (app != null) {
            verifyApplicationReadAccess(app, principal);
        } else if (sub != null) {
            verifySubmissionReadAccess(sub, principal);
        }

        return mapToLinkageDto(linkage, app, sub);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LinkageConflictDto> getPendingConflictsForCompany(Long companyId, UserPrincipal principal) {
        verifyRecruiterOrAdminForCompany(companyId, principal);
        List<ReferralApplicationLinkageConflictEntity> conflicts =
                conflictRepository.findByCompanyIdAndConflictStatus(companyId, LinkageConflictStatus.PENDING_REVIEW);
        return conflicts.stream().map(this::mapConflictToDto).toList();
    }

    @Override
    @Transactional
    public ReferralApplicationLinkageDto resolveLinkageConflict(Long conflictId, ResolveLinkageConflictRequest request, UserPrincipal principal) {
        ReferralApplicationLinkageConflictEntity conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new ReferralNotFoundException("Attribution conflict record not found: " + conflictId));

        verifyRecruiterOrAdminForCompany(conflict.getCompanyId(), principal);

        if (conflict.getConflictStatus() != LinkageConflictStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Conflict " + conflictId + " has already been resolved with status: " + conflict.getConflictStatus());
        }

        conflict.setResolutionDecision(request.getResolutionDecision());
        conflict.setResolutionReason(request.getResolutionReason() != null ? request.getResolutionReason() : request.getNotes());
        conflict.setResolvedByUserId(principal != null ? principal.getId() : null);
        conflict.setResolvedAt(LocalDateTime.now());

        ReferralApplicationLinkageEntity effectiveLinkage = null;

        if (request.getResolutionDecision() == LinkageResolutionDecision.PRESERVE_EXISTING) {
            conflict.setConflictStatus(LinkageConflictStatus.RESOLVED_PRESERVED);
            if (conflict.getExistingLinkageId() != null) {
                effectiveLinkage = linkageRepository.findById(conflict.getExistingLinkageId()).orElse(null);
                if (effectiveLinkage != null) {
                    recordHistory(effectiveLinkage.getId(), "CONFLICT_RESOLVED", "CONFLICT_PENDING", "PRESERVED",
                            "Preserved existing attribution over competing referral: " + request.getResolutionReason(), principal);
                }
            }
        } else if (request.getResolutionDecision() == LinkageResolutionDecision.REASSIGN_TO_COMPETING) {
            conflict.setConflictStatus(LinkageConflictStatus.RESOLVED_REASSIGNED);

            // Deprecate previous existing linkage
            if (conflict.getExistingLinkageId() != null) {
                linkageRepository.findById(conflict.getExistingLinkageId()).ifPresent(oldLink -> {
                    oldLink.setIsAuthoritative(false);
                    oldLink.setLinkageStatus(LinkageStatus.SUPERSEDED);
                    linkageRepository.save(oldLink);
                    recordHistory(oldLink.getId(), "CORRECTION_APPLIED", "LINKED", "SUPERSEDED",
                            "Attribution superseded by resolution: " + request.getResolutionReason(), principal);
                });
            }

            // Create new linkage for competing referral
            LinkReferralApplicationRequest reassignReq = LinkReferralApplicationRequest.builder()
                    .referralSubmissionId(conflict.getCompetingReferralSubmissionId())
                    .jobApplicationId(conflict.getJobApplicationId())
                    .attributionSource(LinkageAttributionSource.ADMIN_OVERRIDE)
                    .notes("Reassigned by conflict resolution: " + request.getResolutionReason())
                    .build();

            effectiveLinkage = createDirectLinkage(reassignReq, principal);
        } else {
            conflict.setConflictStatus(LinkageConflictStatus.DISMISSED);
        }

        conflictRepository.save(conflict);
        log.info("Resolved attribution conflict {} with decision {}", conflict.getConflictReference(), request.getResolutionDecision());

        return effectiveLinkage != null ? mapToLinkageDto(effectiveLinkage, null, null) : null;
    }

    private ReferralApplicationLinkageEntity createDirectLinkage(LinkReferralApplicationRequest request, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(request.getReferralSubmissionId())
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found: " + request.getReferralSubmissionId()));

        JobApplication application = jobApplicationRepository.findById(request.getJobApplicationId())
                .orElseThrow(() -> new ReferralNotFoundException("Job application not found: " + request.getJobApplicationId()));

        String linkageRef = "LNK-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .linkageReference(linkageRef)
                .referralSubmissionId(submission.getId())
                .jobApplicationId(application.getId())
                .companyId(application.getCompanyId())
                .jobId(application.getJobId())
                .candidateUserId(application.getUserId() != null ? application.getUserId() : submission.getCandidateUserId())
                .referrerUserId(submission.getReferrerUserId())
                .campaignId(submission.getCampaignId())
                .resumeDocumentId(application.getResumeDocumentId())
                .linkageStatus(LinkageStatus.LINKED)
                .attributionSource(request.getAttributionSource())
                .attributionTimestamp(LocalDateTime.now())
                .isAuthoritative(true)
                .metadata(request.getNotes())
                .createdByUserId(principal != null ? principal.getId() : null)
                .build();

        ReferralApplicationLinkageEntity saved = linkageRepository.save(linkage);
        recordHistory(saved.getId(), "CREATED_BY_RESOLUTION", null, "LINKED", request.getNotes(), principal);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LinkageHistoryDto> getLinkageHistory(Long linkageId, UserPrincipal principal) {
        ReferralApplicationLinkageEntity linkage = linkageRepository.findById(linkageId)
                .orElseThrow(() -> new ReferralNotFoundException("Linkage not found with ID: " + linkageId));

        verifyCompanyAccess(linkage.getCompanyId(), principal);

        List<ReferralApplicationLinkageHistoryEntity> histories = historyRepository.findByLinkageIdOrderByCreatedAtDesc(linkageId);
        return histories.stream().map(h -> LinkageHistoryDto.builder()
                .id(h.getId())
                .linkageId(h.getLinkageId())
                .actionType(h.getActionType())
                .previousState(h.getPreviousState())
                .newState(h.getNewState())
                .changeReason(h.getChangeReason())
                .actorUserId(h.getActorUserId())
                .actorRole(h.getActorRole())
                .createdAt(h.getCreatedAt())
                .build()).toList();
    }

    private ReferralApplicationLinkageConflictEntity recordConflict(
            Long applicationId,
            Long existingLinkageId,
            Long competingSubmissionId,
            Long companyId,
            LinkageConflictType type,
            String details
    ) {
        String cnfRef = "CNF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        ReferralApplicationLinkageConflictEntity conflict = ReferralApplicationLinkageConflictEntity.builder()
                .conflictReference(cnfRef)
                .jobApplicationId(applicationId)
                .existingLinkageId(existingLinkageId)
                .competingReferralSubmissionId(competingSubmissionId)
                .companyId(companyId)
                .conflictType(type)
                .conflictStatus(LinkageConflictStatus.PENDING_REVIEW)
                .conflictDetails(details)
                .build();

        return conflictRepository.save(conflict);
    }

    private void recordHistory(Long linkageId, String action, String prev, String next, String reason, UserPrincipal principal) {
        String role = "SYSTEM";
        if (principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()) {
            role = principal.getAuthorities().iterator().next().getAuthority();
        }

        ReferralApplicationLinkageHistoryEntity history = ReferralApplicationLinkageHistoryEntity.builder()
                .linkageId(linkageId)
                .actionType(action)
                .previousState(prev)
                .newState(next)
                .changeReason(reason)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorRole(role)
                .build();

        historyRepository.save(history);
    }

    private ReferralApplicationLinkageDto mapToLinkageDto(
            ReferralApplicationLinkageEntity entity,
            JobApplication application,
            ReferralSubmissionEntity submission
    ) {
        String candidateName = null;
        String candidateEmail = null;
        String jobTitle = null;
        String companyName = null;

        if (application != null) {
            candidateName = application.getCandidateNameSnapshot();
            candidateEmail = application.getCandidateEmailSnapshot();
            jobTitle = application.getJobTitle();
            companyName = application.getCompanyName();
        }

        if (submission != null && candidateName == null) {
            candidateName = (submission.getCandidateFirstName() != null ? submission.getCandidateFirstName() + " " : "") +
                            (submission.getCandidateLastName() != null ? submission.getCandidateLastName() : "");
            candidateEmail = submission.getCandidateEmail();
        }

        return ReferralApplicationLinkageDto.builder()
                .id(entity.getId())
                .linkageReference(entity.getLinkageReference())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .jobApplicationId(entity.getJobApplicationId())
                .companyId(entity.getCompanyId())
                .jobId(entity.getJobId())
                .candidateUserId(entity.getCandidateUserId())
                .referrerUserId(entity.getReferrerUserId())
                .campaignId(entity.getCampaignId())
                .attributionId(entity.getAttributionId())
                .resumeDocumentId(entity.getResumeDocumentId())
                .resumeCompletenessValidationId(entity.getResumeCompletenessValidationId())
                .linkageStatus(entity.getLinkageStatus())
                .attributionSource(entity.getAttributionSource())
                .attributionTimestamp(entity.getAttributionTimestamp())
                .isAuthoritative(entity.getIsAuthoritative())
                .metadata(entity.getMetadata())
                .candidateName(candidateName)
                .candidateEmail(candidateEmail)
                .jobTitle(jobTitle)
                .companyName(companyName)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private LinkageConflictDto mapConflictToDto(ReferralApplicationLinkageConflictEntity c) {
        return LinkageConflictDto.builder()
                .id(c.getId())
                .conflictReference(c.getConflictReference())
                .jobApplicationId(c.getJobApplicationId())
                .existingLinkageId(c.getExistingLinkageId())
                .competingReferralSubmissionId(c.getCompetingReferralSubmissionId())
                .companyId(c.getCompanyId())
                .conflictType(c.getConflictType())
                .conflictStatus(c.getConflictStatus())
                .conflictDetails(c.getConflictDetails())
                .resolutionDecision(c.getResolutionDecision())
                .resolutionReason(c.getResolutionReason())
                .resolvedByUserId(c.getResolvedByUserId())
                .resolvedAt(c.getResolvedAt())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private void verifyLinkageAccess(ReferralSubmissionEntity submission, JobApplication application, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;

        // Recruiter for company
        if (isRecruiterForCompany(submission.getCompanyId(), principal)) return;

        // Candidate matching both
        boolean isCandApp = application.getUserId() != null && application.getUserId().equals(principal.getId());
        boolean isCandSub = submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId());
        if (isCandApp && isCandSub) return;

        // Referrer
        if (submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId())) return;

        throw new ReferralAccessDeniedException("User is not authorized to link this referral to this application");
    }

    private void verifyApplicationReadAccess(JobApplication application, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;
        if (application.getCompanyId() != null && isRecruiterForCompany(application.getCompanyId(), principal)) return;
        if (application.getUserId() != null && application.getUserId().equals(principal.getId())) return;
        if (application.getCandidateEmailSnapshot() != null && application.getCandidateEmailSnapshot().equalsIgnoreCase(principal.getEmail())) return;

        throw new ReferralAccessDeniedException("User is not authorized to view attribution for this application");
    }

    private void verifySubmissionReadAccess(ReferralSubmissionEntity submission, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;
        if (isRecruiterForCompany(submission.getCompanyId(), principal)) return;
        if (submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId())) return;
        if (submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId())) return;
        if (submission.getCandidateEmail() != null && submission.getCandidateEmail().equalsIgnoreCase(principal.getEmail())) return;

        throw new ReferralAccessDeniedException("User is not authorized to view applications for this referral");
    }

    private void verifyCompanyAccess(Long companyId, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;
        if (isRecruiterForCompany(companyId, principal)) return;

        throw new ReferralAccessDeniedException("User is not authorized for company: " + companyId);
    }

    private void verifyRecruiterOrAdminForCompany(Long companyId, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;
        if (isRecruiterForCompany(companyId, principal)) return;

        throw new ReferralAccessDeniedException("Recruiter or administrator privileges required for company: " + companyId);
    }

    private boolean isAdmin(UserPrincipal principal) {
        if (principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isRecruiterOrAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN") ||
                               a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }

    private boolean isRecruiterForCompany(Long companyId, UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasRole = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
        if (!hasRole) return false;

        Long tenantCompanyId = com.hyrrapp.common.tenant.TenantContextHolder.getTenantId();
        if (tenantCompanyId != null && companyId != null && !tenantCompanyId.equals(companyId)) {
            return false;
        }
        return true;
    }
}

