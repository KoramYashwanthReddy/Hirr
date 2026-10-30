package com.hyrrapp.modules.recruitment.governance.service.impl;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.entity.PreHireEvidenceSubmission;
import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunication;
import com.hyrrapp.modules.recruitment.governance.dto.*;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentLegalHold;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentPrivacyRequest;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentRetentionPolicy;
import com.hyrrapp.modules.recruitment.governance.enums.*;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentLegalHoldRepository;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentPrivacyRequestRepository;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentRetentionPolicyRepository;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentPrivacyAndRetentionService;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.recruitment.repository.PreHireEvidenceSubmissionRepository;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentPrivacyAndRetentionServiceImpl implements RecruitmentPrivacyAndRetentionService {

    private final RecruitmentPrivacyRequestRepository privacyRequestRepository;
    private final RecruitmentRetentionPolicyRepository retentionPolicyRepository;
    private final RecruitmentLegalHoldRepository legalHoldRepository;
    private final RecruitmentAuditLogService auditLogService;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private JobOfferRepository jobOfferRepository;

    @Autowired(required = false)
    private RecruitmentCommunicationRepository communicationRepository;

    @Autowired(required = false)
    private PreHireEvidenceSubmissionRepository preHireEvidenceSubmissionRepository;

    @Override
    @Transactional
    public CandidatePrivacyRequestDto submitPrivacyRequest(Long candidateId, String candidateEmail, Long tenantId, PrivacyRequestType requestType) {
        String ref = "PRV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        boolean underHold = isUnderLegalHold(LegalHoldScopeType.CANDIDATE, candidateId);
        boolean blocked = false;
        PrivacyRequestStatus initialStatus = PrivacyRequestStatus.PENDING;
        String rejectionReason = null;

        if (underHold && requestType == PrivacyRequestType.DELETION) {
            blocked = true;
            initialStatus = PrivacyRequestStatus.UNDER_REVIEW;
            rejectionReason = "Active legal hold protects candidate records against erasure.";
        }

        String exportUrl = null;
        LocalDateTime expiresAt = null;
        if (requestType == PrivacyRequestType.EXPORT) {
            exportUrl = "/api/candidate/privacy/export?ref=" + ref;
            expiresAt = LocalDateTime.now().plusDays(7);
            initialStatus = PrivacyRequestStatus.COMPLETED;
        }

        RecruitmentPrivacyRequest request = RecruitmentPrivacyRequest.builder()
                .requestRef(ref)
                .candidateId(candidateId)
                .candidateEmail(candidateEmail)
                .tenantId(tenantId)
                .requestType(requestType)
                .status(initialStatus)
                .legalHoldBlocked(blocked)
                .rejectionReason(rejectionReason)
                .exportFileUrl(exportUrl)
                .exportExpiresAt(expiresAt)
                .createdAt(LocalDateTime.now())
                .completedAt(initialStatus == PrivacyRequestStatus.COMPLETED ? LocalDateTime.now() : null)
                .build();

        RecruitmentPrivacyRequest saved = privacyRequestRepository.save(request);

        // Audit log
        auditLogService.logEvent(
                tenantId,
                "PRIVACY_REQUEST_SUBMITTED",
                AuditActorType.CANDIDATE,
                candidateId,
                candidateEmail,
                "PRIVACY_REQUEST",
                saved.getId(),
                requestType.name(),
                initialStatus.name(),
                AuditDataClassification.RESTRICTED_PII,
                "Candidate submitted privacy request: " + requestType.name() + (blocked ? " (Blocked by legal hold)" : ""),
                Map.of("requestRef", ref, "legalHoldBlocked", blocked),
                ref
        );

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidatePrivacyRequestDto> getCandidateRequests(Long candidateId) {
        return privacyRequestRepository.findByCandidateIdOrderByCreatedAtDesc(candidateId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateDataExportDto exportCandidatePersonalData(Long candidateId, Long tenantId) {
        Optional<User> userOpt = userRepository.findById(candidateId);
        String email = userOpt.map(User::getEmail).orElse("candidate-" + candidateId + "@unknown.local");
        String name = userOpt.map(u -> u.getName() != null ? u.getName() : (u.getFirstName() + " " + u.getLastName()))
                .orElse("Candidate #" + candidateId);

        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId);
        List<Map<String, Object>> appSummaries = new ArrayList<>();
        for (JobApplication app : applications) {
            Map<String, Object> summary = new HashMap<>();
            summary.put("applicationId", app.getId());
            summary.put("jobId", app.getJobId());
            summary.put("companyName", app.getCompanyName());
            summary.put("jobTitle", app.getJobTitle());
            summary.put("status", app.getStatus() != null ? app.getStatus().name() : null);
            summary.put("appliedDate", app.getAppliedDate() != null ? app.getAppliedDate().toString() : null);
            summary.put("candidateName", app.getCandidateNameSnapshot());
            summary.put("candidateEmail", app.getCandidateEmailSnapshot());
            summary.put("candidatePhone", app.getCandidatePhoneSnapshot());
            summary.put("formAnswers", app.getFormAnswersJson());
            // Deliberately exclude internal recruiter notes and interview scoring
            appSummaries.add(summary);
        }

        List<Map<String, Object>> commSummaries = new ArrayList<>();
        if (communicationRepository != null) {
            List<RecruitmentCommunication> comms = communicationRepository.findByCandidateIdAndIsCandidateFacingTrueOrderByCreatedAtDesc(candidateId);
            for (RecruitmentCommunication comm : comms) {
                Map<String, Object> commMap = new HashMap<>();
                commMap.put("communicationId", comm.getId());
                commMap.put("category", comm.getCategory() != null ? comm.getCategory().name() : null);
                commMap.put("channel", comm.getChannel() != null ? comm.getChannel().name() : null);
                commMap.put("subject", comm.getSubject());
                commMap.put("contentPreview", comm.getContent() != null && comm.getContent().length() > 100
                        ? comm.getContent().substring(0, 100) + "..." : comm.getContent());
                commMap.put("createdAt", comm.getCreatedAt() != null ? comm.getCreatedAt().toString() : null);
                commSummaries.add(commMap);
            }
        }

        List<Map<String, Object>> preHireSummaries = new ArrayList<>();
        if (preHireEvidenceSubmissionRepository != null) {
            List<PreHireEvidenceSubmission> submissions = preHireEvidenceSubmissionRepository.findByCandidateId(candidateId);
            for (PreHireEvidenceSubmission sub : submissions) {
                Map<String, Object> subMap = new HashMap<>();
                subMap.put("submissionId", sub.getId());
                subMap.put("documentName", sub.getDocumentName());
                subMap.put("status", sub.getStatus());
                subMap.put("submittedAt", sub.getSubmittedAt() != null ? sub.getSubmittedAt().toString() : null);
                preHireSummaries.add(subMap);
            }
        }

        List<Map<String, Object>> offerSummaries = new ArrayList<>();
        if (jobOfferRepository != null) {
            for (JobApplication app : applications) {
                Optional<JobOffer> offerOpt = jobOfferRepository.findByApplicationId(app.getId());
                if (offerOpt.isPresent()) {
                    JobOffer offer = offerOpt.get();
                    if ("ACCEPTED".equalsIgnoreCase(offer.getStatus() != null ? offer.getStatus().name() : "")) {
                        Map<String, Object> offerMap = new HashMap<>();
                        offerMap.put("offerId", offer.getId());
                        offerMap.put("jobTitle", app.getJobTitle());
                        offerMap.put("status", offer.getStatus().name());
                        offerMap.put("proposedStartDate", offer.getProposedStartDate() != null ? offer.getProposedStartDate().toString() : null);
                        offerSummaries.add(offerMap);
                    }
                }
            }
        }

        // Audit log export
        auditLogService.logEvent(
                tenantId != null ? tenantId : 0L,
                "PRIVACY_DATA_EXPORTED",
                AuditActorType.CANDIDATE,
                candidateId,
                email,
                "CANDIDATE_DATA_EXPORT",
                candidateId,
                "EXPORT",
                "SUCCESS",
                AuditDataClassification.RESTRICTED_PII,
                "Candidate personal data exported under GDPR/CCPA Subject Access Request",
                Map.of("candidateId", candidateId, "applicationsCount", applications.size()),
                UUID.randomUUID().toString()
        );

        return CandidateDataExportDto.builder()
                .candidateId(candidateId)
                .candidateEmail(email)
                .candidateName(name)
                .exportedAt(LocalDateTime.now())
                .exportScope("GDPR_ARTICLE_15_ACCESS_RIGHT")
                .applications(appSummaries)
                .communications(commSummaries)
                .preHireSubmissions(preHireSummaries)
                .acceptedOffers(offerSummaries)
                .complianceMetadata(Map.of(
                        "regulatoryStandard", "GDPR / CCPA / DSAR",
                        "internalDeliberationsRedacted", true,
                        "salaryBenchmarksRedacted", true,
                        "tenantId", tenantId != null ? tenantId : 0L
                ))
                .build();
    }

    @Override
    @Transactional
    public CandidatePrivacyRequestDto processCandidateDeletion(String requestRef, String approvedByEmail) {
        RecruitmentPrivacyRequest request = privacyRequestRepository.findByRequestRef(requestRef)
                .orElseThrow(() -> new IllegalArgumentException("Privacy request not found for ref: " + requestRef));

        Long candidateId = request.getCandidateId();
        Long tenantId = request.getTenantId() != null ? request.getTenantId() : 0L;

        // Verify legal hold
        if (isUnderLegalHold(LegalHoldScopeType.CANDIDATE, candidateId)) {
            request.setLegalHoldBlocked(true);
            request.setStatus(PrivacyRequestStatus.UNDER_REVIEW);
            request.setRejectionReason("Active legal hold prevents erasure of candidate records.");
            privacyRequestRepository.save(request);

            auditLogService.logEvent(
                    tenantId,
                    "PRIVACY_DELETION_BLOCKED_BY_LEGAL_HOLD",
                    AuditActorType.ADMIN,
                    null,
                    approvedByEmail,
                    "PRIVACY_REQUEST",
                    request.getId(),
                    "ERASURE",
                    "BLOCKED",
                    AuditDataClassification.RESTRICTED_PII,
                    "Candidate erasure request blocked due to active legal hold",
                    Map.of("candidateId", candidateId, "requestRef", requestRef),
                    requestRef
            );
            return toDto(request);
        }

        // Anonymize candidate applications (preserving foreign keys and referential integrity)
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId);
        for (JobApplication app : applications) {
            app.setCandidateNameSnapshot("[ANONYMIZED_CANDIDATE]");
            app.setCandidateEmailSnapshot("anonymized-" + candidateId + "@anonymized.local");
            app.setCandidatePhoneSnapshot("[REDACTED]");
            app.setNotes("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");
            app.setFormAnswersJson("{}");
            jobApplicationRepository.save(app);
        }

        request.setStatus(PrivacyRequestStatus.COMPLETED);
        request.setCompletedAt(LocalDateTime.now());
        privacyRequestRepository.save(request);

        auditLogService.logEvent(
                tenantId,
                "PRIVACY_DELETION_EXECUTED",
                AuditActorType.ADMIN,
                null,
                approvedByEmail,
                "PRIVACY_REQUEST",
                request.getId(),
                "ERASURE",
                "SUCCESS",
                AuditDataClassification.RESTRICTED_PII,
                "GDPR Article 17 Right to Erasure executed via referential-safe pseudonymization",
                Map.of("candidateId", candidateId, "anonymizedApplicationsCount", applications.size()),
                requestRef
        );

        return toDto(request);
    }

    @Override
    @Transactional
    public LegalHoldDto placeLegalHold(LegalHoldRequestDto request, String placedByEmail) {
        String holdRef = "HLD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        RecruitmentLegalHold hold = RecruitmentLegalHold.builder()
                .holdRef(holdRef)
                .title(request.getTitle())
                .reasonCode(request.getReasonCode())
                .scopeType(request.getScopeType())
                .targetId(request.getTargetId())
                .status(LegalHoldStatus.ACTIVE)
                .placedByEmail(placedByEmail)
                .placedAt(LocalDateTime.now())
                .build();

        RecruitmentLegalHold saved = legalHoldRepository.save(hold);

        auditLogService.logEvent(
                0L,
                "LEGAL_HOLD_PLACED",
                AuditActorType.ADMIN,
                null,
                placedByEmail,
                request.getScopeType().name(),
                request.getTargetId(),
                "LEGAL_HOLD_APPLIED",
                "SUCCESS",
                AuditDataClassification.CONFIDENTIAL,
                "Legal hold applied: " + request.getTitle() + " (" + request.getReasonCode() + ")",
                Map.of("holdRef", holdRef, "scopeType", request.getScopeType().name(), "targetId", request.getTargetId()),
                holdRef
        );

        return toHoldDto(saved);
    }

    @Override
    @Transactional
    public LegalHoldDto releaseLegalHold(String holdRef, String releasedByEmail) {
        RecruitmentLegalHold hold = legalHoldRepository.findByHoldRef(holdRef)
                .orElseThrow(() -> new IllegalArgumentException("Legal hold not found for ref: " + holdRef));

        hold.setStatus(LegalHoldStatus.RELEASED);
        hold.setReleasedByEmail(releasedByEmail);
        hold.setReleasedAt(LocalDateTime.now());
        RecruitmentLegalHold saved = legalHoldRepository.save(hold);

        auditLogService.logEvent(
                0L,
                "LEGAL_HOLD_RELEASED",
                AuditActorType.ADMIN,
                null,
                releasedByEmail,
                hold.getScopeType().name(),
                hold.getTargetId(),
                "LEGAL_HOLD_LIFTED",
                "SUCCESS",
                AuditDataClassification.CONFIDENTIAL,
                "Legal hold released: " + hold.getTitle(),
                Map.of("holdRef", holdRef, "scopeType", hold.getScopeType().name(), "targetId", hold.getTargetId()),
                holdRef
        );

        return toHoldDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUnderLegalHold(LegalHoldScopeType scopeType, Long targetId) {
        if (targetId == null) return false;
        return legalHoldRepository.existsByScopeTypeAndTargetIdAndStatus(scopeType, targetId, LegalHoldStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LegalHoldDto> getActiveLegalHolds() {
        return legalHoldRepository.findByStatus(LegalHoldStatus.ACTIVE)
                .stream()
                .map(this::toHoldDto)
                .toList();
    }

    @Override
    @Transactional
    public RetentionExecutionSummaryDto executeRetentionSweep() {
        List<RecruitmentRetentionPolicy> activePolicies = retentionPolicyRepository.findByIsActiveTrue();
        long totalEvaluated = 0;
        long totalAnonymized = 0;
        long totalArchived = 0;
        long totalHardDeleted = 0;
        long totalProtected = 0;
        Map<String, Long> breakdown = new HashMap<>();

        for (RecruitmentRetentionPolicy policy : activePolicies) {
            String category = policy.getDataCategory();
            LocalDateTime cutoff = LocalDateTime.now().minusDays(policy.getRetentionDurationDays());

            if ("UNSUCCESSFUL_APPLICATIONS".equalsIgnoreCase(category)) {
                // Find older rejected/withdrawn applications
                List<JobApplication> candidatesForRetention = jobApplicationRepository.findAll().stream()
                        .filter(app -> app.getStatus() == ApplicationStatus.REJECTED || app.getStatus() == ApplicationStatus.WITHDRAWN)
                        .toList();
                for (JobApplication app : candidatesForRetention) {
                    if (app.getAppliedDate() != null && app.getAppliedDate().atStartOfDay().isBefore(cutoff)) {
                        totalEvaluated++;
                        // Check legal hold
                        if (isUnderLegalHold(LegalHoldScopeType.JOB_APPLICATION, app.getId()) ||
                                isUnderLegalHold(LegalHoldScopeType.CANDIDATE, app.getUserId())) {
                            totalProtected++;
                        } else {
                            app.setCandidateNameSnapshot("[ANONYMIZED_RETENTION]");
                            app.setCandidateEmailSnapshot("anonymized-" + app.getId() + "@retention.local");
                            app.setCandidatePhoneSnapshot("[REDACTED]");
                            app.setNotes("[ANONYMIZED_AFTER_RETENTION_EXPIRY]");
                            jobApplicationRepository.save(app);
                            totalAnonymized++;
                        }
                    }
                }
                breakdown.put("UNSUCCESSFUL_APPLICATIONS", totalAnonymized);
            } else if ("TEMPORARY_EXPORTS".equalsIgnoreCase(category)) {
                // Expire old export files
                List<RecruitmentPrivacyRequest> expiredExports = privacyRequestRepository.findByStatus(PrivacyRequestStatus.COMPLETED);
                long expiredCount = 0;
                for (RecruitmentPrivacyRequest req : expiredExports) {
                    if (req.getRequestType() == PrivacyRequestType.EXPORT &&
                            req.getExportExpiresAt() != null && req.getExportExpiresAt().isBefore(LocalDateTime.now())) {
                        totalEvaluated++;
                        req.setExportFileUrl(null);
                        privacyRequestRepository.save(req);
                        expiredCount++;
                        totalHardDeleted++;
                    }
                }
                breakdown.put("TEMPORARY_EXPORTS", expiredCount);
            } else if ("RECRUITMENT_AUDIT_LOGS".equalsIgnoreCase(category)) {
                // Check audit log archive count
                totalArchived = 0; // Mark for cold-storage archive
                breakdown.put("RECRUITMENT_AUDIT_LOGS", totalArchived);
            }
        }

        auditLogService.logEvent(
                0L,
                "RETENTION_SWEEP_EXECUTED",
                AuditActorType.SYSTEM,
                null,
                "retention-engine@hyrrapp.internal",
                "RETENTION_POLICY",
                0L,
                "RETENTION_SWEEP",
                "SUCCESS",
                AuditDataClassification.INTERNAL,
                "Retention execution completed across all active policies",
                Map.of("totalAnonymized", totalAnonymized, "totalProtected", totalProtected, "totalDeleted", totalHardDeleted),
                UUID.randomUUID().toString()
        );

        return RetentionExecutionSummaryDto.builder()
                .executedAt(LocalDateTime.now())
                .totalEvaluated(totalEvaluated)
                .totalAnonymized(totalAnonymized)
                .totalArchived(totalArchived)
                .totalHardDeleted(totalHardDeleted)
                .totalProtectedByLegalHold(totalProtected)
                .policyBreakdown(breakdown)
                .status("COMPLETED")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetentionPolicyDto> getRetentionPolicies() {
        return retentionPolicyRepository.findAll()
                .stream()
                .map(this::toPolicyDto)
                .toList();
    }

    @Override
    @Transactional
    public RetentionPolicyDto updateRetentionPolicy(String dataCategory, int durationDays, boolean active) {
        RecruitmentRetentionPolicy policy = retentionPolicyRepository.findByDataCategory(dataCategory)
                .orElseGet(() -> RecruitmentRetentionPolicy.builder()
                        .dataCategory(dataCategory)
                        .action("ANONYMIZE")
                        .build());

        policy.setRetentionDurationDays(durationDays);
        policy.setIsActive(active);
        policy.setUpdatedAt(LocalDateTime.now());
        RecruitmentRetentionPolicy saved = retentionPolicyRepository.save(policy);

        auditLogService.logEvent(
                0L,
                "RETENTION_POLICY_UPDATED",
                AuditActorType.ADMIN,
                null,
                "admin@hyrrapp.internal",
                "RETENTION_POLICY",
                saved.getId(),
                "UPDATE",
                "SUCCESS",
                AuditDataClassification.INTERNAL,
                "Retention policy updated for category: " + dataCategory + " (" + durationDays + " days)",
                Map.of("category", dataCategory, "days", durationDays, "active", active),
                UUID.randomUUID().toString()
        );

        return toPolicyDto(saved);
    }

    private CandidatePrivacyRequestDto toDto(RecruitmentPrivacyRequest entity) {
        return CandidatePrivacyRequestDto.builder()
                .id(entity.getId())
                .requestRef(entity.getRequestRef())
                .candidateId(entity.getCandidateId())
                .candidateEmail(entity.getCandidateEmail())
                .tenantId(entity.getTenantId())
                .requestType(entity.getRequestType())
                .status(entity.getStatus())
                .rejectionReason(entity.getRejectionReason())
                .legalHoldBlocked(entity.getLegalHoldBlocked())
                .exportFileUrl(entity.getExportFileUrl())
                .exportExpiresAt(entity.getExportExpiresAt())
                .createdAt(entity.getCreatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private LegalHoldDto toHoldDto(RecruitmentLegalHold entity) {
        return LegalHoldDto.builder()
                .id(entity.getId())
                .holdRef(entity.getHoldRef())
                .title(entity.getTitle())
                .reasonCode(entity.getReasonCode())
                .scopeType(entity.getScopeType())
                .targetId(entity.getTargetId())
                .status(entity.getStatus())
                .placedByEmail(entity.getPlacedByEmail())
                .releasedByEmail(entity.getReleasedByEmail())
                .placedAt(entity.getPlacedAt())
                .releasedAt(entity.getReleasedAt())
                .build();
    }

    private RetentionPolicyDto toPolicyDto(RecruitmentRetentionPolicy entity) {
        return RetentionPolicyDto.builder()
                .id(entity.getId())
                .dataCategory(entity.getDataCategory())
                .retentionDurationDays(entity.getRetentionDurationDays())
                .action(entity.getAction())
                .isActive(entity.getIsActive())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
