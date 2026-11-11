package com.hyrrapp.modules.referral.consent.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.entity.ReferralEvidenceAccessAuditEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.*;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateDisclosureRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralEvidenceAccessAuditRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralVerificationEvidenceRepository;
import com.hyrrapp.modules.referral.consent.service.EmploymentVerificationEvidenceService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmploymentVerificationEvidenceServiceImpl implements EmploymentVerificationEvidenceService {

    private static final long MAX_FILE_SIZE_BYTES = 25 * 1024 * 1024; // 25 MB
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword"
    );

    private final ReferralVerificationEvidenceRepository evidenceRepository;
    private final ReferralEvidenceAccessAuditRepository auditRepository;
    private final ReferralCandidateConsentRepository consentRepository;
    private final ReferralCandidateDisclosureRepository disclosureRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final TransactionalOutboxService outboxService;

    @Override
    @Transactional
    public VerificationEvidenceDto submitEvidence(SubmitEvidenceRequest request, UserPrincipal principal) {
        if (request == null) {
            throw new ReferralValidationException("SubmitEvidenceRequest cannot be null");
        }
        if (request.getJobApplicationId() == null) {
            throw new ReferralValidationException("jobApplicationId is required");
        }
        if (request.getEvidenceCategory() == null) {
            throw new ReferralValidationException("evidenceCategory is required");
        }
        if (request.getDocumentReference() == null || request.getDocumentReference().trim().isEmpty()) {
            throw new ReferralValidationException("documentReference is required");
        }
        if (request.getFileName() == null || request.getFileName().trim().isEmpty()) {
            throw new ReferralValidationException("fileName is required");
        }
        if (request.getContentType() == null || request.getContentType().trim().isEmpty()) {
            throw new ReferralValidationException("contentType is required");
        }
        if (request.getFileSizeBytes() == null || request.getFileSizeBytes() <= 0) {
            throw new ReferralValidationException("fileSizeBytes must be greater than 0");
        }
        if (request.getFileSizeBytes() > MAX_FILE_SIZE_BYTES) {
            throw new ReferralValidationException("File size exceeds maximum allowable limit of 25MB");
        }
        if (!ALLOWED_CONTENT_TYPES.contains(request.getContentType().trim().toLowerCase())) {
            throw new ReferralValidationException("Unsupported contentType: " + request.getContentType());
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralVerificationEvidenceEntity> cached = evidenceRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return VerificationEvidenceDto.fromEntity(cached.get());
            }
        }

        JobApplication application = jobApplicationRepository.findById(request.getJobApplicationId())
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + request.getJobApplicationId()));

        Long candidateUserId = application.getUserId();
        if (principal != null && !isAdmin(principal) && !isCompanyStaff(principal, application.getCompanyId())) {
            if (!principal.getId().equals(candidateUserId)) {
                throw new ReferralAccessDeniedException("Candidates may only submit evidence for their own job applications");
            }
        }

        Long referralSubmissionId = request.getReferralSubmissionId();
        if (referralSubmissionId == null) {
            Optional<ReferralApplicationLinkageEntity> activeLinkage = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(request.getJobApplicationId());
            if (activeLinkage.isPresent()) {
                referralSubmissionId = activeLinkage.get().getReferralSubmissionId();
            }
        }

        RetentionClassification classification = request.getRetentionClassification() != null
                ? request.getRetentionClassification()
                : RetentionClassification.STANDARD_RECRUITMENT;

        LocalDateTime retentionExpires = classification == RetentionClassification.VERIFIED_EMPLOYMENT_AUDIT
                ? LocalDateTime.now().plusYears(10)
                : LocalDateTime.now().plusYears(7);

        ReferralVerificationEvidenceEntity entity = ReferralVerificationEvidenceEntity.builder()
                .jobApplicationId(request.getJobApplicationId())
                .referralSubmissionId(referralSubmissionId)
                .companyId(application.getCompanyId())
                .candidateUserId(candidateUserId)
                .verificationRecordId(request.getVerificationRecordId())
                .verificationRecordType(request.getVerificationRecordType())
                .evidenceCategory(request.getEvidenceCategory())
                .documentReference(request.getDocumentReference().trim())
                .fileName(request.getFileName().trim())
                .contentType(request.getContentType().trim().toLowerCase())
                .fileSizeBytes(request.getFileSizeBytes())
                .fileChecksumSha256(request.getFileChecksumSha256())
                .evidenceSource(request.getEvidenceSource() != null ? request.getEvidenceSource() : EvidenceSource.CANDIDATE_SUBMISSION)
                .submittedByUserId(principal != null ? principal.getId() : candidateUserId)
                .submittedAt(LocalDateTime.now())
                .verificationStatus(EvidenceVerificationStatus.PENDING_REVIEW)
                .retentionClassification(classification)
                .retentionExpiresAt(retentionExpires)
                .isArchived(false)
                .idempotencyKey(request.getIdempotencyKey())
                .correlationId(UUID.randomUUID().toString())
                .build();

        ReferralVerificationEvidenceEntity saved = evidenceRepository.save(entity);

        recordAudit(saved.getId(), principal != null ? principal.getId() : candidateUserId,
                resolveActorRole(principal), saved.getCompanyId(), EvidenceAccessType.METADATA_VIEW, "Evidence document submitted", null, null);

        publishOutboxEvent(EventType.VERIFICATION_EVIDENCE_RECORDED, "VERIFICATION_EVIDENCE", saved.getId(), saved.getCompanyId(),
                Map.of(
                        "evidenceId", saved.getId(),
                        "jobApplicationId", saved.getJobApplicationId(),
                        "companyId", saved.getCompanyId(),
                        "candidateUserId", saved.getCandidateUserId(),
                        "evidenceCategory", saved.getEvidenceCategory().name(),
                        "verificationStatus", saved.getVerificationStatus().name()
                ));

        log.info("Saved verification evidence id={} for applicationId={}, category={}", saved.getId(), saved.getJobApplicationId(), saved.getEvidenceCategory());
        return VerificationEvidenceDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public VerificationEvidenceDto reviewEvidence(Long evidenceId, ReviewEvidenceRequest request, UserPrincipal principal) {
        if (evidenceId == null) {
            throw new ReferralValidationException("evidenceId is required");
        }
        if (request == null || request.getDecision() == null) {
            throw new ReferralValidationException("Review decision is required");
        }

        verifyRecruiterOrAdminRole(principal);

        ReferralVerificationEvidenceEntity evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ReferralNotFoundException("Verification evidence not found: " + evidenceId));

        validateCompanyAccess(evidence.getCompanyId(), principal);

        if (request.getDecision() != EvidenceVerificationStatus.ACCEPTED &&
                request.getDecision() != EvidenceVerificationStatus.REJECTED &&
                request.getDecision() != EvidenceVerificationStatus.ADDITIONAL_EVIDENCE_REQUESTED) {
            throw new ReferralValidationException("Review decision must be ACCEPTED, REJECTED, or ADDITIONAL_EVIDENCE_REQUESTED");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            if (request.getIdempotencyKey().trim().equals(evidence.getIdempotencyKey()) &&
                    evidence.getVerificationStatus() == request.getDecision()) {
                return VerificationEvidenceDto.fromEntity(evidence);
            }
        }

        evidence.setVerificationStatus(request.getDecision());
        evidence.setReviewedByUserId(principal != null ? principal.getId() : null);
        evidence.setReviewedAt(LocalDateTime.now());
        evidence.setReviewDecisionNotes(request.getReviewNotes());

        ReferralVerificationEvidenceEntity updated = evidenceRepository.save(evidence);

        recordAudit(updated.getId(), principal != null ? principal.getId() : 0L,
                resolveActorRole(principal), updated.getCompanyId(), EvidenceAccessType.VERIFICATION_INSPECTION,
                "Decision rendered: " + request.getDecision() + (request.getReviewNotes() != null ? " Notes: " + request.getReviewNotes() : ""),
                null, null);

        EventType eventType = request.getDecision() == EvidenceVerificationStatus.ADDITIONAL_EVIDENCE_REQUESTED
                ? EventType.ADDITIONAL_EVIDENCE_REQUESTED
                : EventType.VERIFICATION_EVIDENCE_REVIEWED;

        publishOutboxEvent(eventType, "VERIFICATION_EVIDENCE", updated.getId(), updated.getCompanyId(),
                Map.of(
                        "evidenceId", updated.getId(),
                        "jobApplicationId", updated.getJobApplicationId(),
                        "companyId", updated.getCompanyId(),
                        "candidateUserId", updated.getCandidateUserId(),
                        "decision", request.getDecision().name(),
                        "reviewerUserId", principal != null ? principal.getId() : 0
                ));

        log.info("Reviewed verification evidence id={} decision={}", updated.getId(), request.getDecision());
        return VerificationEvidenceDto.fromEntity(updated);
    }

    @Override
    @Transactional
    public VerificationEvidenceDto getEvidenceById(Long evidenceId, String accessReason, String clientIp, String userAgent, UserPrincipal principal) {
        if (evidenceId == null) {
            throw new ReferralValidationException("evidenceId is required");
        }

        ReferralVerificationEvidenceEntity evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ReferralNotFoundException("Verification evidence not found: " + evidenceId));

        validateEvidenceReadAccess(evidence, principal);

        recordAudit(evidence.getId(), principal != null ? principal.getId() : 0L,
                resolveActorRole(principal), evidence.getCompanyId(), EvidenceAccessType.METADATA_VIEW,
                accessReason != null ? accessReason : "Inspected evidence record", clientIp, userAgent);

        return VerificationEvidenceDto.fromEntity(evidence);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationEvidenceDto> getEvidenceForApplication(Long applicationId, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateApplicationAccess(application, principal);

        return evidenceRepository.findByJobApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                .map(VerificationEvidenceDto::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VerificationEvidenceDto> listPendingReview(Pageable pageable, UserPrincipal principal) {
        verifyRecruiterOrAdminRole(principal);

        Long tenantId = TenantContextHolder.getTenantId();
        if (isAdmin(principal) && tenantId == null) {
            return evidenceRepository.findByVerificationStatusOrderByCreatedAtAsc(EvidenceVerificationStatus.PENDING_REVIEW, pageable)
                    .map(VerificationEvidenceDto::fromEntity);
        }

        Long companyId = tenantId;
        if (companyId == null) {
            throw new ReferralValidationException("Company context is required to list pending verification reviews");
        }

        return evidenceRepository.findByCompanyIdAndVerificationStatusOrderByCreatedAtAsc(
                        companyId, EvidenceVerificationStatus.PENDING_REVIEW, pageable)
                .map(VerificationEvidenceDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceAccessAuditDto> getAuditTrailForEvidence(Long evidenceId, UserPrincipal principal) {
        if (evidenceId == null) {
            throw new ReferralValidationException("evidenceId is required");
        }

        ReferralVerificationEvidenceEntity evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new ReferralNotFoundException("Verification evidence not found: " + evidenceId));

        verifyRecruiterOrAdminRole(principal);
        validateCompanyAccess(evidence.getCompanyId(), principal);

        return auditRepository.findByEvidenceIdOrderByAccessedAtDesc(evidenceId).stream()
                .map(EvidenceAccessAuditDto::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConsentVerificationComplianceSummaryDto getComplianceSummary(Long applicationId, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateApplicationAccess(application, principal);

        Optional<ReferralApplicationLinkageEntity> linkage = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId);
        boolean isReferred = linkage.isPresent();
        Long referralSubmissionId = linkage.map(ReferralApplicationLinkageEntity::getReferralSubmissionId).orElse(null);

        boolean recruitmentConsent = consentRepository.existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
                applicationId, ConsentPurpose.RECRUITMENT_APPLICATION, ConsentStatus.GRANTED);
        boolean referralConsent = !isReferred || consentRepository.existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
                applicationId, ConsentPurpose.REFERRAL_ATTRIBUTION, ConsentStatus.GRANTED);
        boolean evidenceConsent = consentRepository.existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
                applicationId, ConsentPurpose.VERIFICATION_EVIDENCE_PROCESSING, ConsentStatus.GRANTED);

        boolean consentCompliant = recruitmentConsent && referralConsent;

        boolean disclosureAcknowledged = false;
        if (isReferred) {
            disclosureAcknowledged = disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(applicationId)
                    .map(d -> d.getDisclosureStatus() == DisclosureStatus.ACKNOWLEDGED)
                    .orElse(false);
        } else {
            disclosureAcknowledged = true;
        }
        boolean disclosureCompliant = disclosureAcknowledged;

        List<ReferralVerificationEvidenceEntity> evidences = evidenceRepository.findByJobApplicationIdOrderByCreatedAtDesc(applicationId);
        int total = evidences.size();
        int pending = 0;
        int accepted = 0;
        int rejected = 0;

        for (ReferralVerificationEvidenceEntity ev : evidences) {
            if (ev.getVerificationStatus() == EvidenceVerificationStatus.PENDING_REVIEW) pending++;
            else if (ev.getVerificationStatus() == EvidenceVerificationStatus.ACCEPTED) accepted++;
            else if (ev.getVerificationStatus() == EvidenceVerificationStatus.REJECTED) rejected++;
        }

        boolean evidenceCompliant = accepted > 0 || (total == 0 && !isReferred);

        List<String> issues = new ArrayList<>();
        if (!recruitmentConsent) {
            issues.add("Candidate recruitment application consent is not active or has been withdrawn");
        }
        if (isReferred && !referralConsent) {
            issues.add("Candidate referral attribution consent is not active or has been withdrawn");
        }
        if (isReferred && !disclosureAcknowledged) {
            issues.add("Referral disclosure has not yet been acknowledged by candidate");
        }
        if (pending > 0) {
            issues.add(pending + " verification evidence document(s) pending recruiter review");
        }
        if (rejected > 0 && accepted == 0) {
            issues.add("Submitted verification evidence was rejected and requires re-submission");
        }

        boolean overallCompliant = consentCompliant && disclosureCompliant && issues.isEmpty();

        return ConsentVerificationComplianceSummaryDto.builder()
                .jobApplicationId(applicationId)
                .candidateUserId(application.getUserId())
                .referralSubmissionId(referralSubmissionId)
                .isReferredApplication(isReferred)
                .recruitmentApplicationConsentActive(recruitmentConsent)
                .referralAttributionConsentActive(referralConsent)
                .verificationEvidenceProcessingConsentActive(evidenceConsent)
                .consentCompliant(consentCompliant)
                .referralDisclosureAcknowledged(disclosureAcknowledged)
                .disclosureCompliant(disclosureCompliant)
                .totalEvidenceCount(total)
                .pendingReviewEvidenceCount(pending)
                .acceptedEvidenceCount(accepted)
                .rejectedEvidenceCount(rejected)
                .evidenceCompliant(evidenceCompliant)
                .overallCompliant(overallCompliant)
                .complianceIssues(issues)
                .build();
    }

    private void recordAudit(Long evidenceId, Long actorUserId, String actorRole, Long companyId,
                             EvidenceAccessType accessType, String accessReason, String ipAddress, String userAgent) {
        ReferralEvidenceAccessAuditEntity audit = ReferralEvidenceAccessAuditEntity.builder()
                .evidenceId(evidenceId)
                .actorUserId(actorUserId != null ? actorUserId : 0L)
                .actorRole(actorRole != null ? actorRole : "SYSTEM")
                .companyId(companyId != null ? companyId : 0L)
                .accessType(accessType)
                .accessReason(accessReason)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .build();
        auditRepository.save(audit);
    }

    private void validateEvidenceReadAccess(ReferralVerificationEvidenceEntity evidence, UserPrincipal principal) {
        if (principal == null || isAdmin(principal)) return;
        if (principal.getId().equals(evidence.getCandidateUserId())) return;
        if (isCompanyStaff(principal, evidence.getCompanyId())) return;

        throw new ReferralAccessDeniedException("Access denied to verification evidence record");
    }

    private void validateApplicationAccess(JobApplication application, UserPrincipal principal) {
        if (principal == null || isAdmin(principal)) return;
        if (principal.getId().equals(application.getUserId())) return;
        if (isCompanyStaff(principal, application.getCompanyId())) return;

        throw new ReferralAccessDeniedException("Access denied to application verification records");
    }

    private void validateCompanyAccess(Long companyId, UserPrincipal principal) {
        if (principal == null || isAdmin(principal)) return;
        Long tenant = TenantContextHolder.getTenantId();
        if (companyId != null && tenant != null && !companyId.equals(tenant)) {
            throw new ReferralAccessDeniedException("Access denied: cross-tenant company access prohibited");
        }
    }

    private void verifyRecruiterOrAdminRole(UserPrincipal principal) {
        if (principal == null) return;
        boolean authorized = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN") ||
                        a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_COMPANY_OWNER"));
        if (!authorized) {
            throw new ReferralAccessDeniedException("Recruiter or administrator privileges required for evidence review");
        }
    }

    private boolean isCompanyStaff(UserPrincipal principal, Long companyId) {
        if (principal == null) return false;
        boolean matchesRole = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_COMPANY_OWNER"));
        Long tenant = TenantContextHolder.getTenantId();
        return matchesRole && (companyId == null || tenant == null || companyId.equals(tenant));
    }

    private boolean isAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        return principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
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
        return "USER";
    }

    private void publishOutboxEvent(EventType eventType, String aggregateType, Long aggregateId, Long tenantId, Map<String, Object> payload) {
        if (outboxService == null) return;
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType.name())
                .aggregateType(aggregateType)
                .aggregateId(String.valueOf(aggregateId))
                .tenantId(tenantId)
                .occurredAt(Instant.now())
                .payload(payload)
                .build();
        outboxService.recordEnvelope(envelope);
        log.info("Emitted outbox event {} for {} {}", eventType, aggregateType, aggregateId);
    }
}

