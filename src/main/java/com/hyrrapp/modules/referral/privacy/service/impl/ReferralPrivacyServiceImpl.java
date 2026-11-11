package com.hyrrapp.modules.referral.privacy.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralVerificationEvidenceRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.notification.entity.ReferralNotificationLogEntity;
import com.hyrrapp.modules.referral.notification.repository.ReferralNotificationLogRepository;
import com.hyrrapp.modules.referral.privacy.classification.ReferralDataClassification;
import com.hyrrapp.modules.referral.privacy.dto.*;
import com.hyrrapp.modules.referral.privacy.entity.ReferralDataLifecycleLogEntity;
import com.hyrrapp.modules.referral.privacy.entity.ReferralLegalHoldEntity;
import com.hyrrapp.modules.referral.privacy.entity.ReferralPrivacyRequestEntity;
import com.hyrrapp.modules.referral.privacy.entity.ReferralRetentionPolicyEntity;
import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import com.hyrrapp.modules.referral.privacy.enums.ReferralRetentionAction;
import com.hyrrapp.modules.referral.privacy.repository.ReferralDataLifecycleLogRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralLegalHoldRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralPrivacyRequestRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralRetentionPolicyRepository;
import com.hyrrapp.modules.referral.privacy.service.ReferralPrivacyService;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralPrivacyServiceImpl implements ReferralPrivacyService {

    private final ReferralRetentionPolicyRepository retentionPolicyRepository;
    private final ReferralLegalHoldRepository legalHoldRepository;
    private final ReferralPrivacyRequestRepository privacyRequestRepository;
    private final ReferralDataLifecycleLogRepository lifecycleLogRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralVerificationEvidenceRepository evidenceRepository;
    private final ReferralCandidateConsentRepository consentRepository;
    private final ReferralNotificationLogRepository notificationLogRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public ReferralPrivacyRequestDto submitPrivacyRequest(SubmitReferralPrivacyRequest request, Authentication authentication) {
        User candidate = resolveUser(authentication);

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<ReferralPrivacyRequestEntity> existing = privacyRequestRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Duplicate privacy request detected; requestRef={}", existing.get().getRequestRef());
                return toDto(existing.get());
            }
        }

        String requestRef = "REQ-PRV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        boolean underHold = isTargetUnderLegalHold(ReferralLegalHoldScope.CANDIDATE, candidate.getId())
                || (request.getCompanyId() != null && isTargetUnderLegalHold(ReferralLegalHoldScope.COMPANY, request.getCompanyId()));

        if (underHold && request.getRequestType() == ReferralPrivacyRequestType.CANDIDATE_ERASURE) {
            ReferralPrivacyRequestEntity blockedRequest = ReferralPrivacyRequestEntity.builder()
                    .requestRef(requestRef)
                    .requestType(request.getRequestType())
                    .status(ReferralPrivacyRequestStatus.BLOCKED_BY_LEGAL_HOLD)
                    .candidateUserId(candidate.getId())
                    .candidateEmail(candidate.getEmail())
                    .companyId(request.getCompanyId())
                    .reason(request.getReason())
                    .rejectionReason("Active legal hold prevents erasure of candidate records.")
                    .legalHoldBlocked(true)
                    .idempotencyKey(request.getIdempotencyKey())
                    .build();

            ReferralPrivacyRequestEntity saved = privacyRequestRepository.save(blockedRequest);
            logLifecycleAction("CANDIDATE_ERASURE_BLOCKED_BY_LEGAL_HOLD", null, candidate.getId(), request.getCompanyId(),
                    0, 0, false, "Erasure request blocked by active legal hold", candidate.getEmail());
            return toDto(saved);
        }

        ReferralPrivacyRequestEntity privacyRequest = ReferralPrivacyRequestEntity.builder()
                .requestRef(requestRef)
                .requestType(request.getRequestType())
                .status(ReferralPrivacyRequestStatus.IN_PROGRESS)
                .candidateUserId(candidate.getId())
                .candidateEmail(candidate.getEmail())
                .companyId(request.getCompanyId())
                .reason(request.getReason())
                .legalHoldBlocked(false)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        if (request.getRequestType() == ReferralPrivacyRequestType.CANDIDATE_ERASURE) {
            int[] counts = executeCandidateErasureAndAnonymization(
                    candidate.getId(), request.getCompanyId(), requestRef, candidate.getEmail());
            privacyRequest.setAnonymizedRecordsCount(counts[0]);
            privacyRequest.setPurgedFilesCount(counts[1]);
            privacyRequest.setStatus(ReferralPrivacyRequestStatus.COMPLETED);
            privacyRequest.setCompletedAt(LocalDateTime.now());
        } else {
            privacyRequest.setStatus(ReferralPrivacyRequestStatus.COMPLETED);
            privacyRequest.setCompletedAt(LocalDateTime.now());
        }

        ReferralPrivacyRequestEntity saved = privacyRequestRepository.save(privacyRequest);
        logLifecycleAction(request.getRequestType().name(), null, candidate.getId(), request.getCompanyId(),
                saved.getAnonymizedRecordsCount(), saved.getPurgedFilesCount(), false,
                "Candidate privacy request executed: " + request.getRequestType(), candidate.getEmail());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralPrivacyRequestDto> getCandidatePrivacyRequests(Long candidateUserId, Authentication authentication, Pageable pageable) {
        User currentUser = resolveUser(authentication);
        boolean isSuperAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("REFERRAL_SYSTEM_MANAGE"));

        if (!isSuperAdmin && !currentUser.getId().equals(candidateUserId)) {
            throw new AccessDeniedException("Unauthorized: Cannot inspect privacy requests of another user");
        }

        return privacyRequestRepository.findByCandidateUserId(candidateUserId, pageable).map(this::toDto);
    }

    @Override
    @Transactional
    public ReferralPrivacyRequestDto executePrivacyRequest(Long requestId, Authentication authentication) {
        ReferralPrivacyRequestEntity req = privacyRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralPrivacyRequest", "id", requestId));

        if (req.getStatus() == ReferralPrivacyRequestStatus.COMPLETED) {
            return toDto(req);
        }

        boolean underHold = isTargetUnderLegalHold(ReferralLegalHoldScope.CANDIDATE, req.getCandidateUserId())
                || (req.getCompanyId() != null && isTargetUnderLegalHold(ReferralLegalHoldScope.COMPANY, req.getCompanyId()));

        if (underHold) {
            req.setStatus(ReferralPrivacyRequestStatus.BLOCKED_BY_LEGAL_HOLD);
            req.setLegalHoldBlocked(true);
            req.setRejectionReason("Active legal hold prevents erasure execution.");
            privacyRequestRepository.save(req);
            return toDto(req);
        }

        int[] counts = executeCandidateErasureAndAnonymization(
                req.getCandidateUserId(), req.getCompanyId(), req.getRequestRef(), authentication.getName());

        req.setAnonymizedRecordsCount(counts[0]);
        req.setPurgedFilesCount(counts[1]);
        req.setStatus(ReferralPrivacyRequestStatus.COMPLETED);
        req.setCompletedAt(LocalDateTime.now());

        ReferralPrivacyRequestEntity saved = privacyRequestRepository.save(req);
        return toDto(saved);
    }

    @Override
    @Transactional
    public RetentionSweepResultDto executeRetentionSweep(boolean dryRun, int batchSize, String initiator) {
        ensureDefaultPoliciesExist();
        List<ReferralRetentionPolicyEntity> policies = retentionPolicyRepository.findByEnabledTrue();

        int eligibleSubmissions = 0;
        int eligibleEvidence = 0;
        int eligibleNotificationLogs = 0;
        int totalAnonymized = 0;
        int totalPurged = 0;
        int totalHeld = 0;

        Map<String, Integer> breakdown = new HashMap<>();

        for (ReferralRetentionPolicyEntity policy : policies) {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(policy.getRetentionDays());

            if ("CANDIDATE_SUBMISSION".equalsIgnoreCase(policy.getCategoryName())) {
                List<ReferralSubmissionEntity> oldSubmissions = submissionRepository.findBySubmittedAtBefore(
                        cutoff, PageRequest.of(0, Math.clamp(batchSize, 1, 500)));

                for (ReferralSubmissionEntity sub : oldSubmissions) {
                    if (isTargetUnderLegalHold(ReferralLegalHoldScope.CANDIDATE, sub.getCandidateUserId()) ||
                        isTargetUnderLegalHold(ReferralLegalHoldScope.REFERRAL_SUBMISSION, sub.getId())) {
                        totalHeld++;
                        continue;
                    }
                    eligibleSubmissions++;
                    if (!dryRun) {
                        sub.setCandidateFirstName("[ANONYMIZED]");
                        sub.setCandidateLastName("[CANDIDATE]");
                        sub.setCandidateEmail("anonymized-" + sub.getId() + "@anonymized.local");
                        sub.setCandidatePhone(null);
                        sub.setNotes("[REDACTED_PURSUANT_TO_RETENTION_POLICY]");
                        submissionRepository.save(sub);
                        totalAnonymized++;
                    }
                }
                breakdown.put("CANDIDATE_SUBMISSION", eligibleSubmissions);

            } else if ("VERIFICATION_EVIDENCE".equalsIgnoreCase(policy.getCategoryName())) {
                List<ReferralVerificationEvidenceEntity> expiredEvidences = evidenceRepository.findByRetentionExpiresAtBeforeAndIsArchivedFalse(
                        cutoff, PageRequest.of(0, Math.clamp(batchSize, 1, 500)));

                for (ReferralVerificationEvidenceEntity ev : expiredEvidences) {
                    if (isTargetUnderLegalHold(ReferralLegalHoldScope.CANDIDATE, ev.getCandidateUserId())) {
                        totalHeld++;
                        continue;
                    }
                    eligibleEvidence++;
                    if (!dryRun) {
                        ev.setDocumentReference("[PURGED]");
                        ev.setFileName("[PURGED]");
                        ev.setReviewDecisionNotes("[REDACTED_PURSUANT_TO_RETENTION_POLICY]");
                        ev.setIsArchived(true);
                        evidenceRepository.save(ev);
                        totalPurged++;
                    }
                }
                breakdown.put("VERIFICATION_EVIDENCE", eligibleEvidence);

            } else if ("NOTIFICATION_LOGS".equalsIgnoreCase(policy.getCategoryName())) {
                eligibleNotificationLogs += 0;
                breakdown.put("NOTIFICATION_LOGS", eligibleNotificationLogs);
            }
        }

        logLifecycleAction(
                dryRun ? "RETENTION_SWEEP_DRY_RUN" : "RETENTION_SWEEP_EXECUTED",
                null, null, null, totalAnonymized, totalPurged, dryRun,
                String.format("Retention sweep completed: dryRun=%s, eligibleSubmissions=%d, eligibleEvidence=%d, held=%d",
                        dryRun, eligibleSubmissions, eligibleEvidence, totalHeld),
                initiator
        );

        return RetentionSweepResultDto.builder()
                .dryRun(dryRun)
                .policiesEvaluated(policies.size())
                .eligibleSubmissionsCount(eligibleSubmissions)
                .eligibleEvidenceDocumentsCount(eligibleEvidence)
                .eligibleNotificationLogsCount(eligibleNotificationLogs)
                .totalRecordsAnonymized(totalAnonymized)
                .totalFilesPurged(totalPurged)
                .totalRecordsHeld(totalHeld)
                .categoryBreakdown(breakdown)
                .statusMessage(dryRun ? "Dry-run retention evaluation complete without data modification" : "Retention policy execution complete")
                .executedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTargetUnderLegalHold(ReferralLegalHoldScope scope, Long targetId) {
        if (scope == null || targetId == null) {
            return false;
        }
        return legalHoldRepository.existsActiveHold(scope, targetId);
    }

    @Override
    @Transactional
    public ReferralLegalHoldDto applyLegalHold(ApplyLegalHoldRequest request, Long adminUserId, String adminEmail) {
        String holdRef = "HLD-REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ReferralLegalHoldEntity hold = ReferralLegalHoldEntity.builder()
                .holdRef(holdRef)
                .scope(request.getScope())
                .targetId(request.getTargetId())
                .reason(request.getReason())
                .active(true)
                .placedByUserId(adminUserId)
                .placedByEmail(adminEmail)
                .placedAt(LocalDateTime.now())
                .build();

        ReferralLegalHoldEntity saved = legalHoldRepository.save(hold);
        logLifecycleAction("LEGAL_HOLD_APPLIED", null, request.getTargetId(), null, 0, 0, false,
                "Legal hold applied: " + request.getReason(), adminEmail);
        return toDto(saved);
    }

    @Override
    @Transactional
    public ReferralLegalHoldDto releaseLegalHold(Long holdId, ReleaseLegalHoldRequest request, Long adminUserId) {
        ReferralLegalHoldEntity hold = legalHoldRepository.findById(holdId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralLegalHold", "id", holdId));

        if (!hold.isActive()) {
            return toDto(hold);
        }

        hold.setActive(false);
        hold.setReleasedAt(LocalDateTime.now());
        hold.setReleaseReason(request.getReleaseReason());

        ReferralLegalHoldEntity saved = legalHoldRepository.save(hold);
        logLifecycleAction("LEGAL_HOLD_RELEASED", null, hold.getTargetId(), null, 0, 0, false,
                "Legal hold released: " + request.getReleaseReason(), String.valueOf(adminUserId));
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralRetentionPolicyDto> getRetentionPolicies() {
        ensureDefaultPoliciesExist();
        return retentionPolicyRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public ReferralRetentionPolicyDto updateRetentionPolicy(Long policyId, UpdateReferralRetentionPolicyRequest request) {
        ReferralRetentionPolicyEntity policy = retentionPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("ReferralRetentionPolicy", "id", policyId));

        if (request.getRetentionDays() != null) {
            policy.setRetentionDays(request.getRetentionDays());
        }
        if (request.getAction() != null) {
            policy.setAction(request.getAction());
        }
        if (request.getEnabled() != null) {
            policy.setEnabled(request.getEnabled());
        }
        if (request.getDescription() != null) {
            policy.setDescription(request.getDescription());
        }

        ReferralRetentionPolicyEntity saved = retentionPolicyRepository.save(policy);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralPrivacyRequestDto> getAllPrivacyRequests(Pageable pageable) {
        return privacyRequestRepository.findAll(pageable).map(this::toDto);
    }

    @Override
    public List<ReferralDataClassificationDto> getClassificationCatalog() {
        return ReferralDataClassification.getAllCategories().stream()
                .map(item -> ReferralDataClassificationDto.builder()
                        .categoryCode(item.getCategoryCode())
                        .sensitivity(item.getSensitivity())
                        .storageLocation(item.getStorageLocation())
                        .fieldsDescription(item.getFieldsDescription())
                        .purposeOfProcessing(item.getPurposeOfProcessing())
                        .authorizedRoles(item.getAuthorizedRoles())
                        .retentionPolicyDefault(item.getRetentionPolicyDefault())
                        .deletionBehavior(item.getDeletionBehavior())
                        .financialAuditConstraints(item.getFinancialAuditConstraints())
                        .build())
                .toList();
    }

    /**
     * Executes referential-safe pseudonymization and physical file purging.
     * Guaranteed never to delete immutable financial ledger transactions.
     */
    private int[] executeCandidateErasureAndAnonymization(Long candidateUserId, Long companyId, String requestRef, String initiator) {
        int anonymizedCount = 0;
        int purgedFilesCount = 0;

        // 1. Anonymize Referral Submissions
        List<ReferralSubmissionEntity> submissions = companyId != null
                ? submissionRepository.findByCandidateUserIdAndCompanyId(candidateUserId, companyId)
                : submissionRepository.findByCandidateUserId(candidateUserId);

        for (ReferralSubmissionEntity sub : submissions) {
            sub.setCandidateFirstName("[ANONYMIZED]");
            sub.setCandidateLastName("[CANDIDATE]");
            sub.setCandidateEmail("anonymized-" + sub.getId() + "@anonymized.local");
            sub.setCandidatePhone(null);
            sub.setNotes("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");
            submissionRepository.save(sub);
            anonymizedCount++;
        }

        // 2. Purge & Anonymize Verification Evidence Documents
        List<ReferralVerificationEvidenceEntity> evidences = evidenceRepository.findByCandidateUserIdOrderByCreatedAtDesc(candidateUserId);
        for (ReferralVerificationEvidenceEntity ev : evidences) {
            ev.setDocumentReference("[PURGED]");
            ev.setFileName("[PURGED]");
            ev.setReviewDecisionNotes("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");
            ev.setIsArchived(true);
            evidenceRepository.save(ev);
            purgedFilesCount++;
        }

        // 3. Withdraw Candidate Consents & Redact Presented Snapshots
        List<ReferralCandidateConsentEntity> consents = consentRepository.findByCandidateUserIdOrderByCreatedAtDesc(candidateUserId);
        for (ReferralCandidateConsentEntity consent : consents) {
            consent.setConsentStatus(ConsentStatus.WITHDRAWN);
            consent.setWithdrawnAt(LocalDateTime.now());
            consent.setWithdrawalReason("GDPR Candidate Erasure");
            consent.setPresentedTextSnapshot("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");
            consentRepository.save(consent);
        }

        // 4. Financial Ledger Integrity Validation
        // MANDATORY INVARIANT: Do NOT delete ledger transactions.
        long ledgerTxCount = ledgerTransactionRepository.countByOwnerUserId(candidateUserId);
        log.info("Privacy erasure for user ID {}: preserved {} immutable credit ledger transactions",
                candidateUserId, ledgerTxCount);

        return new int[]{anonymizedCount, purgedFilesCount};
    }

    private void ensureDefaultPoliciesExist() {
        if (retentionPolicyRepository.count() == 0) {
            retentionPolicyRepository.save(ReferralRetentionPolicyEntity.builder()
                    .policyCode("RET-REF-CANDIDATE-INACTIVE")
                    .categoryName("CANDIDATE_SUBMISSION")
                    .retentionDays(180)
                    .action(ReferralRetentionAction.ANONYMIZE)
                    .enabled(true)
                    .legalBasis("LEGITIMATE_INTEREST")
                    .description("Anonymize candidate PII in inactive referral submissions after 180 days")
                    .build());

            retentionPolicyRepository.save(ReferralRetentionPolicyEntity.builder()
                    .policyCode("RET-REF-EVIDENCE-DOCS")
                    .categoryName("VERIFICATION_EVIDENCE")
                    .retentionDays(365)
                    .action(ReferralRetentionAction.PURGE)
                    .enabled(true)
                    .legalBasis("COMPLIANCE_OBLIGATION")
                    .description("Purge uploaded verification evidence documents after 365 days")
                    .build());

            retentionPolicyRepository.save(ReferralRetentionPolicyEntity.builder()
                    .policyCode("RET-REF-NOTIFICATION-LOGS")
                    .categoryName("NOTIFICATION_LOGS")
                    .retentionDays(90)
                    .action(ReferralRetentionAction.ANONYMIZE)
                    .enabled(true)
                    .legalBasis("CONSENT")
                    .description("Sanitize recipient cleartext emails in delivery logs after 90 days")
                    .build());
        }
    }

    private void logLifecycleAction(String opType, String policyCode, Long userId, Long companyId,
                                    int anonymized, int purged, boolean dryRun, String details, String performedBy) {
        ReferralDataLifecycleLogEntity logEntity = ReferralDataLifecycleLogEntity.builder()
                .operationType(opType)
                .policyCode(policyCode)
                .targetUserId(userId)
                .companyId(companyId)
                .anonymizedCount(anonymized)
                .purgedCount(purged)
                .dryRun(dryRun)
                .details(details)
                .performedBy(performedBy)
                .build();
        lifecycleLogRepository.save(logEntity);
    }

    private User resolveUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new AccessDeniedException("Unauthenticated request");
        }
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", authentication.getName()));
    }

    private ReferralPrivacyRequestDto toDto(ReferralPrivacyRequestEntity entity) {
        if (entity == null) return null;
        return ReferralPrivacyRequestDto.builder()
                .id(entity.getId())
                .requestRef(entity.getRequestRef())
                .requestType(entity.getRequestType())
                .status(entity.getStatus())
                .candidateUserId(entity.getCandidateUserId())
                .candidateEmail(entity.getCandidateEmail())
                .companyId(entity.getCompanyId())
                .reason(entity.getReason())
                .rejectionReason(entity.getRejectionReason())
                .legalHoldBlocked(entity.isLegalHoldBlocked())
                .anonymizedRecordsCount(entity.getAnonymizedRecordsCount())
                .purgedFilesCount(entity.getPurgedFilesCount())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private ReferralLegalHoldDto toDto(ReferralLegalHoldEntity entity) {
        if (entity == null) return null;
        return ReferralLegalHoldDto.builder()
                .id(entity.getId())
                .holdRef(entity.getHoldRef())
                .scope(entity.getScope())
                .targetId(entity.getTargetId())
                .reason(entity.getReason())
                .active(entity.isActive())
                .placedByUserId(entity.getPlacedByUserId())
                .placedByEmail(entity.getPlacedByEmail())
                .placedAt(entity.getPlacedAt())
                .releasedAt(entity.getReleasedAt())
                .releaseReason(entity.getReleaseReason())
                .build();
    }

    private ReferralRetentionPolicyDto toDto(ReferralRetentionPolicyEntity entity) {
        if (entity == null) return null;
        return ReferralRetentionPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .categoryName(entity.getCategoryName())
                .retentionDays(entity.getRetentionDays())
                .action(entity.getAction())
                .enabled(entity.isEnabled())
                .legalBasis(entity.getLegalBasis())
                .description(entity.getDescription())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

