package com.hyrrapp.modules.referral.consent.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateDisclosureEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralConsentHistoryEntity;
import com.hyrrapp.modules.referral.consent.model.CaptureMethod;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import com.hyrrapp.modules.referral.consent.model.DisclosureStatus;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateDisclosureRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralConsentHistoryRepository;
import com.hyrrapp.modules.referral.consent.service.CandidateConsentService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CandidateConsentServiceImpl implements CandidateConsentService {

    private final ReferralCandidateConsentRepository consentRepository;
    private final ReferralConsentHistoryRepository historyRepository;
    private final ReferralCandidateDisclosureRepository disclosureRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final TransactionalOutboxService outboxService;

    @Override
    @Transactional
    public CandidateConsentDto captureConsent(CaptureConsentRequest request, String clientIp, String userAgent, UserPrincipal principal) {
        if (request == null) {
            throw new ReferralValidationException("CaptureConsentRequest cannot be null");
        }
        if (request.getConsentPurpose() == null) {
            throw new ReferralValidationException("consentPurpose is required");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralCandidateConsentEntity> cached = consentRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return CandidateConsentDto.fromEntity(cached.get());
            }
        }

        Long candidateUserId = principal != null ? principal.getId() : null;
        Long companyId = request.getCompanyId();
        Long referralSubmissionId = request.getReferralSubmissionId();
        Long applicationId = request.getApplicationId();

        if (applicationId != null) {
            JobApplication app = jobApplicationRepository.findById(applicationId)
                    .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));
            if (candidateUserId == null) {
                candidateUserId = app.getUserId();
            } else if (!isAdmin(principal) && !candidateUserId.equals(app.getUserId())) {
                throw new ReferralAccessDeniedException("Candidate user ID does not match job application owner");
            }
            if (companyId == null) {
                companyId = app.getCompanyId();
            }
            if (referralSubmissionId == null) {
                Optional<ReferralApplicationLinkageEntity> activeLinkage = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId);
                if (activeLinkage.isPresent()) {
                    referralSubmissionId = activeLinkage.get().getReferralSubmissionId();
                }
            }
        }

        if (candidateUserId == null) {
            throw new ReferralValidationException("candidateUserId could not be determined. Please authenticate or provide a valid applicationId");
        }

        String textSnapshot = request.getPresentedTextSnapshot();
        if (textSnapshot == null || textSnapshot.trim().isEmpty()) {
            textSnapshot = "Consent terms for " + request.getConsentPurpose() + " (Policy " + request.getPolicyVersion() + ")";
        }

        String textHash = request.getPresentedTextHash();
        if (textHash == null || textHash.trim().isEmpty()) {
            textHash = computeSha256(textSnapshot);
        }

        // Check if there is an existing active consent for this application/candidate and purpose
        if (applicationId != null) {
            List<ReferralCandidateConsentEntity> existingList = consentRepository.findByJobApplicationIdAndConsentPurpose(applicationId, request.getConsentPurpose());
            for (ReferralCandidateConsentEntity existing : existingList) {
                if (existing.getConsentStatus() == ConsentStatus.GRANTED) {
                    existing.setConsentStatus(ConsentStatus.SUPERSEDED);
                    consentRepository.save(existing);
                }
            }
        }

        CaptureMethod method = request.getCaptureMethod() != null ? request.getCaptureMethod() : CaptureMethod.WEB_FORM_AFFIRMATIVE;

        ReferralCandidateConsentEntity entity = ReferralCandidateConsentEntity.builder()
                .candidateUserId(candidateUserId)
                .companyId(companyId)
                .jobApplicationId(applicationId)
                .referralSubmissionId(referralSubmissionId)
                .consentPurpose(request.getConsentPurpose())
                .consentStatus(ConsentStatus.GRANTED)
                .policyVersion(request.getPolicyVersion() != null ? request.getPolicyVersion() : "v1")
                .noticeVersion(request.getNoticeVersion() != null ? request.getNoticeVersion() : "v1")
                .presentedTextSnapshot(textSnapshot)
                .presentedTextHash(textHash)
                .captureMethod(method)
                .capturedAt(LocalDateTime.now())
                .idempotencyKey(request.getIdempotencyKey())
                .correlationId(UUID.randomUUID().toString())
                .build();

        ReferralCandidateConsentEntity saved = consentRepository.save(entity);

        ReferralConsentHistoryEntity history = ReferralConsentHistoryEntity.builder()
                .consentId(saved.getId())
                .candidateUserId(candidateUserId)
                .consentPurpose(saved.getConsentPurpose())
                .action("GRANTED")
                .policyVersion(saved.getPolicyVersion())
                .captureMethod(saved.getCaptureMethod())
                .actorUserId(principal != null ? principal.getId() : candidateUserId)
                .notes("Consent recorded affirmatively via " + method)
                .ipAddress(clientIp)
                .userAgent(userAgent)
                .build();
        historyRepository.save(history);

        publishOutboxEvent(EventType.CANDIDATE_CONSENT_RECORDED, "CANDIDATE_CONSENT", saved.getId(), saved.getCompanyId(),
                Map.of(
                        "consentId", saved.getId(),
                        "candidateUserId", saved.getCandidateUserId(),
                        "consentPurpose", saved.getConsentPurpose().name(),
                        "jobApplicationId", saved.getJobApplicationId() != null ? saved.getJobApplicationId() : 0,
                        "referralSubmissionId", saved.getReferralSubmissionId() != null ? saved.getReferralSubmissionId() : 0
                ));

        log.info("Captured consent id={} for candidateId={}, purpose={}", saved.getId(), candidateUserId, saved.getConsentPurpose());
        return CandidateConsentDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public CandidateConsentDto withdrawConsent(Long consentId, WithdrawConsentRequest request, String clientIp, String userAgent, UserPrincipal principal) {
        if (consentId == null) {
            throw new ReferralValidationException("consentId is required");
        }

        ReferralCandidateConsentEntity consent = consentRepository.findById(consentId)
                .orElseThrow(() -> new ReferralNotFoundException("Consent not found: " + consentId));

        if (principal != null && !isAdmin(principal) && !principal.getId().equals(consent.getCandidateUserId())) {
            throw new ReferralAccessDeniedException("Candidates may only withdraw their own consent");
        }

        if (consent.getConsentStatus() == ConsentStatus.WITHDRAWN) {
            return CandidateConsentDto.fromEntity(consent);
        }

        consent.setConsentStatus(ConsentStatus.WITHDRAWN);
        consent.setWithdrawnAt(LocalDateTime.now());
        String reason = (request != null && request.getWithdrawalReason() != null) ? request.getWithdrawalReason() : "Candidate withdrew consent";
        consent.setWithdrawalReason(reason);

        ReferralCandidateConsentEntity updated = consentRepository.save(consent);

        ReferralConsentHistoryEntity history = ReferralConsentHistoryEntity.builder()
                .consentId(updated.getId())
                .candidateUserId(updated.getCandidateUserId())
                .consentPurpose(updated.getConsentPurpose())
                .action("WITHDRAWN")
                .policyVersion(updated.getPolicyVersion())
                .captureMethod(updated.getCaptureMethod())
                .actorUserId(principal != null ? principal.getId() : updated.getCandidateUserId())
                .notes(reason)
                .ipAddress(clientIp)
                .userAgent(userAgent)
                .build();
        historyRepository.save(history);

        publishOutboxEvent(EventType.CANDIDATE_CONSENT_WITHDRAWN, "CANDIDATE_CONSENT", updated.getId(), updated.getCompanyId(),
                Map.of(
                        "consentId", updated.getId(),
                        "candidateUserId", updated.getCandidateUserId(),
                        "consentPurpose", updated.getConsentPurpose().name(),
                        "withdrawalReason", reason
                ));

        log.info("Withdrawn consent id={} for candidateId={}", updated.getId(), updated.getCandidateUserId());
        return CandidateConsentDto.fromEntity(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateConsentDto getConsentById(Long consentId, UserPrincipal principal) {
        if (consentId == null) {
            throw new ReferralValidationException("consentId is required");
        }
        ReferralCandidateConsentEntity consent = consentRepository.findById(consentId)
                .orElseThrow(() -> new ReferralNotFoundException("Consent not found: " + consentId));

        validateReadAccess(consent, principal);
        return CandidateConsentDto.fromEntity(consent);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateConsentDto> getConsentsForCandidate(Long candidateUserId, UserPrincipal principal) {
        if (candidateUserId == null) {
            throw new ReferralValidationException("candidateUserId is required");
        }
        if (principal != null && !isAdmin(principal) && !principal.getId().equals(candidateUserId)) {
            throw new ReferralAccessDeniedException("Candidates may only view their own consents");
        }
        return consentRepository.findByCandidateUserIdOrderByCreatedAtDesc(candidateUserId).stream()
                .map(CandidateConsentDto::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateConsentDto> getConsentsForApplication(Long applicationId, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateApplicationAccess(application, principal);

        return consentRepository.findByJobApplicationIdOrderByCreatedAtDesc(applicationId).stream()
                .map(CandidateConsentDto::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public ReferralDisclosureDto recordReferralDisclosure(Long applicationId, Long referralSubmissionId, Long candidateUserId, Long referrerUserId, String referrerDisplayName, Long campaignId, String campaignName, String noticeText) {
        if (applicationId == null || referralSubmissionId == null) {
            throw new ReferralValidationException("applicationId and referralSubmissionId are required");
        }

        Optional<ReferralCandidateDisclosureEntity> existing = disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(applicationId);
        if (existing.isPresent()) {
            return ReferralDisclosureDto.fromEntity(existing.get());
        }

        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        String sanitizedDisplayName = referrerDisplayName != null && !referrerDisplayName.trim().isEmpty()
                ? referrerDisplayName.trim()
                : "A verified referrer";

        ReferralCandidateDisclosureEntity disclosure = ReferralCandidateDisclosureEntity.builder()
                .candidateUserId(candidateUserId != null ? candidateUserId : app.getUserId())
                .referralSubmissionId(referralSubmissionId)
                .jobApplicationId(applicationId)
                .companyId(app.getCompanyId())
                .jobId(app.getJobId() != null ? app.getJobId() : 0L)
                .referrerDisplayName(sanitizedDisplayName)
                .campaignCode(campaignName != null ? campaignName : "DEFAULT")
                .disclosureStatus(DisclosureStatus.PRESENTED)
                .disclosureNoticeVersion("v1")
                .presentedAt(LocalDateTime.now())
                .correlationId(UUID.randomUUID().toString())
                .build();

        ReferralCandidateDisclosureEntity saved = disclosureRepository.save(disclosure);
        log.info("Recorded referral disclosure id={} for applicationId={}", saved.getId(), applicationId);
        return ReferralDisclosureDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ReferralDisclosureDto acknowledgeReferralDisclosure(AcknowledgeDisclosureRequest request, String clientIp, String userAgent, UserPrincipal principal) {
        if (request == null) {
            throw new ReferralValidationException("AcknowledgeDisclosureRequest cannot be null");
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralCandidateDisclosureEntity> cached = disclosureRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (cached.isPresent()) {
                return ReferralDisclosureDto.fromEntity(cached.get());
            }
        }

        ReferralCandidateDisclosureEntity disclosure = null;
        if (request.getJobApplicationId() != null) {
            disclosure = disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(request.getJobApplicationId())
                    .orElse(null);
        }
        if (disclosure == null && request.getReferralSubmissionId() != null) {
            List<ReferralCandidateDisclosureEntity> list = disclosureRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(request.getReferralSubmissionId());
            if (!list.isEmpty()) {
                disclosure = list.get(0);
            }
        }

        if (disclosure == null) {
            throw new ReferralNotFoundException("Referral disclosure notice not found for given application or referral submission");
        }

        if (principal != null && !isAdmin(principal) && !principal.getId().equals(disclosure.getCandidateUserId())) {
            throw new ReferralAccessDeniedException("Only the referred candidate may acknowledge this referral disclosure");
        }

        if (disclosure.getDisclosureStatus() == DisclosureStatus.ACKNOWLEDGED) {
            return ReferralDisclosureDto.fromEntity(disclosure);
        }

        disclosure.setDisclosureStatus(DisclosureStatus.ACKNOWLEDGED);
        disclosure.setAcknowledgedAt(LocalDateTime.now());
        if (request.getIdempotencyKey() != null) {
            disclosure.setIdempotencyKey(request.getIdempotencyKey().trim());
        }

        ReferralCandidateDisclosureEntity updated = disclosureRepository.save(disclosure);

        publishOutboxEvent(EventType.REFERRAL_DISCLOSURE_ACKNOWLEDGED, "REFERRAL_DISCLOSURE", updated.getId(), updated.getCompanyId(),
                Map.of(
                        "disclosureId", updated.getId(),
                        "candidateUserId", updated.getCandidateUserId(),
                        "jobApplicationId", updated.getJobApplicationId() != null ? updated.getJobApplicationId() : 0,
                        "referralSubmissionId", updated.getReferralSubmissionId(),
                        "status", updated.getDisclosureStatus().name()
                ));

        log.info("Acknowledged referral disclosure id={} by candidateId={}", updated.getId(), updated.getCandidateUserId());
        return ReferralDisclosureDto.fromEntity(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralDisclosureDto getDisclosureByApplicationId(Long applicationId, UserPrincipal principal) {
        if (applicationId == null) {
            throw new ReferralValidationException("applicationId is required");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("JobApplication not found: " + applicationId));

        validateApplicationAccess(application, principal);

        ReferralCandidateDisclosureEntity disclosure = disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(applicationId)
                .orElseThrow(() -> new ReferralNotFoundException("No referral disclosure found for applicationId: " + applicationId));

        return ReferralDisclosureDto.fromEntity(disclosure);
    }

    private void validateReadAccess(ReferralCandidateConsentEntity consent, UserPrincipal principal) {
        if (principal == null || isAdmin(principal)) return;
        if (principal.getId().equals(consent.getCandidateUserId())) return;

        if (consent.getJobApplicationId() != null) {
            Optional<JobApplication> app = jobApplicationRepository.findById(consent.getJobApplicationId());
            if (app.isPresent() && isCompanyStaff(principal, app.get().getCompanyId())) {
                return;
            }
        }
        if (consent.getCompanyId() != null && isCompanyStaff(principal, consent.getCompanyId())) {
            return;
        }

        throw new ReferralAccessDeniedException("Access denied to consent record");
    }

    private void validateApplicationAccess(JobApplication application, UserPrincipal principal) {
        if (principal == null || isAdmin(principal)) return;
        if (principal.getId().equals(application.getUserId())) return;
        if (isCompanyStaff(principal, application.getCompanyId())) return;

        throw new ReferralAccessDeniedException("Access denied to application consents");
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

    private String computeSha256(String input) {
        if (input == null) return null;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            log.warn("Failed to compute SHA-256: {}", e.getMessage());
            return null;
        }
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

