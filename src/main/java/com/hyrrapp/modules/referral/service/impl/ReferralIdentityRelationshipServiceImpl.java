package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralIdentityEvaluationEntity;
import com.hyrrapp.modules.referral.entity.ReferralIdentityFindingEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralIdentityEvaluationRepository;
import com.hyrrapp.modules.referral.repository.ReferralIdentityFindingRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralIdentityRelationshipService;
import com.hyrrapp.modules.referral.service.ReferralRiskAssessmentService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralIdentityRelationshipServiceImpl implements ReferralIdentityRelationshipService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralIdentityEvaluationRepository identityEvaluationRepository;
    private final ReferralIdentityFindingRepository identityFindingRepository;
    private final UserRepository userRepository;
    private final ReferralRiskAssessmentService riskAssessmentService;
    private final ReferralAuditService auditService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuthorizationService authorizationService;

    private static final String POLICY_VERSION = "IDENTITY-POL-V1";

    // =========================================================================
    // 1. EVALUATE IDENTITY RELATIONSHIP
    // =========================================================================

    @Override
    @Transactional
    public ReferralIdentityEvaluationDto evaluateIdentityRelationship(
            Authentication authentication, Long companyId, Long referralId, EvaluateIdentityRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        // Idempotency check
        if (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<ReferralIdentityEvaluationEntity> existing = identityEvaluationRepository
                    .findByCompanyIdAndIdempotencyKey(effectiveCompanyId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Returning existing idempotent identity evaluation #{} for key '{}'",
                        existing.get().getEvaluationReference(), request.getIdempotencyKey());
                return toDto(existing.get(), true);
            }
        }

        // Authoritative referral loading
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralId)
                .filter(s -> Objects.equals(s.getCompanyId(), effectiveCompanyId))
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral submission #" + referralId + " not found for company #" + effectiveCompanyId));

        // Load authoritative participants
        User referrer = userRepository.findById(submission.getReferrerUserId())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referrer user #" + submission.getReferrerUserId() + " not found"));

        User candidateUser = null;
        if (submission.getCandidateUserId() != null) {
            candidateUser = userRepository.findById(submission.getCandidateUserId()).orElse(null);
        } else if (submission.getCandidateEmail() != null && !submission.getCandidateEmail().isBlank()) {
            candidateUser = userRepository.findByEmail(submission.getCandidateEmail().trim().toLowerCase(Locale.ROOT)).orElse(null);
        }

        // Perform Identity Evaluations
        List<ReferralIdentityFindingEntity> findings = new ArrayList<>();
        boolean isSelfReferral = false;
        boolean requiresHumanReview = false;
        IdentityRelationshipType primaryRelationship = IdentityRelationshipType.NO_SUPPORTED_MATCH;
        IdentityEvaluationStatus evaluationStatus = IdentityEvaluationStatus.COMPLETED;

        // Check 1: Direct Account Identity Match
        if (candidateUser != null && referrer.getId().equals(candidateUser.getId())) {
            isSelfReferral = true;
            requiresHumanReview = true;
            primaryRelationship = IdentityRelationshipType.SAME_VERIFIED_ACCOUNT;

            findings.add(ReferralIdentityFindingEntity.builder()
                    .referralId(submission.getId())
                    .companyId(effectiveCompanyId)
                    .relationshipType(IdentityRelationshipType.SAME_VERIFIED_ACCOUNT)
                    .detectionMethod(IdentityDetectionMethod.DIRECT_ACCOUNT_MATCH)
                    .reasonCode("DIRECT_SELF_REFERRAL_ACCOUNT")
                    .title("Direct Account Self-Referral")
                    .explanation("Referrer and candidate resolve to the identical authenticated account identifier (#" + referrer.getId() + ").")
                    .evidenceSource("AUTH_USER_ACCOUNT")
                    .evidenceReference("UserId:" + referrer.getId())
                    .verificationStatus(EvidenceVerificationStatus.VERIFIED)
                    .matchConfidence(IdentityMatchConfidence.CONFIRMED)
                    .findingStatus(IdentityFindingStatus.ACTIVE)
                    .evidenceMetadata("{\"matchedUserId\":" + referrer.getId() + "}")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // Check 2: Verified Email Match
        String referrerEmail = normalizeEmail(referrer.getEmail());
        String candidateSubmissionEmail = normalizeEmail(submission.getCandidateEmail());
        String candidateAccountEmail = candidateUser != null ? normalizeEmail(candidateUser.getEmail()) : null;

        boolean emailMatch = (referrerEmail != null && candidateSubmissionEmail != null && referrerEmail.equalsIgnoreCase(candidateSubmissionEmail))
                || (referrerEmail != null && candidateAccountEmail != null && referrerEmail.equalsIgnoreCase(candidateAccountEmail));

        if (emailMatch && !primaryRelationship.equals(IdentityRelationshipType.SAME_VERIFIED_ACCOUNT)) {
            isSelfReferral = true;
            requiresHumanReview = true;
            primaryRelationship = IdentityRelationshipType.SAME_VERIFIED_EMAIL;

            findings.add(ReferralIdentityFindingEntity.builder()
                    .referralId(submission.getId())
                    .companyId(effectiveCompanyId)
                    .relationshipType(IdentityRelationshipType.SAME_VERIFIED_EMAIL)
                    .detectionMethod(IdentityDetectionMethod.VERIFIED_EMAIL_MATCH)
                    .reasonCode("SHARED_VERIFIED_EMAIL")
                    .title("Shared Verified Email Address")
                    .explanation("Referrer account email matches candidate submission email address.")
                    .evidenceSource("USER_EMAIL")
                    .evidenceReference("EmailDomain:" + extractDomain(referrerEmail))
                    .verificationStatus(EvidenceVerificationStatus.VERIFIED)
                    .matchConfidence(IdentityMatchConfidence.CONFIRMED)
                    .findingStatus(IdentityFindingStatus.ACTIVE)
                    .evidenceMetadata("{\"matchedDomain\":\"" + extractDomain(referrerEmail) + "\"}")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // Check 3: Phone Overlap (Verified / Unverified)
        String referrerPhone = normalizePhone(referrer.getPhone());
        String candidatePhone = candidateUser != null ? normalizePhone(candidateUser.getPhone()) : normalizePhone(submission.getCandidatePhone());

        if (referrerPhone != null && candidatePhone != null && referrerPhone.equals(candidatePhone) && !referrerPhone.isBlank()) {
            boolean isPhoneVerified = Boolean.TRUE.equals(referrer.getTwoFactorEnabled())
                    && candidateUser != null && Boolean.TRUE.equals(candidateUser.getTwoFactorEnabled());
            IdentityRelationshipType phoneRel = isPhoneVerified ? IdentityRelationshipType.SAME_VERIFIED_PHONE : IdentityRelationshipType.POTENTIAL_IDENTITY_OVERLAP;

            if (!isSelfReferral) {
                primaryRelationship = phoneRel;
                requiresHumanReview = true;
            }

            findings.add(ReferralIdentityFindingEntity.builder()
                    .referralId(submission.getId())
                    .companyId(effectiveCompanyId)
                    .relationshipType(phoneRel)
                    .detectionMethod(isPhoneVerified ? IdentityDetectionMethod.VERIFIED_PHONE_MATCH : IdentityDetectionMethod.UNVERIFIED_ATTRIBUTE_OVERLAP)
                    .reasonCode(isPhoneVerified ? "SHARED_VERIFIED_PHONE" : "SHARED_UNVERIFIED_PHONE")
                    .title(isPhoneVerified ? "Shared Verified Phone Number" : "Potential Phone Overlap")
                    .explanation(isPhoneVerified
                            ? "Referrer and candidate share an authoritatively verified phone number."
                            : "Referrer and candidate profile records share the same unverified phone number.")
                    .evidenceSource("USER_PHONE")
                    .evidenceReference("PhoneLength:" + referrerPhone.length())
                    .verificationStatus(isPhoneVerified ? EvidenceVerificationStatus.VERIFIED : EvidenceVerificationStatus.UNVERIFIED)
                    .matchConfidence(isPhoneVerified ? IdentityMatchConfidence.HIGH : IdentityMatchConfidence.MEDIUM)
                    .findingStatus(IdentityFindingStatus.ACTIVE)
                    .evidenceMetadata("{\"phoneDigits\":" + referrerPhone.length() + "}")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        // Check 4: Missing Candidate Account / Incomplete Evidence
        if (candidateUser == null && !isSelfReferral && findings.isEmpty()) {
            primaryRelationship = IdentityRelationshipType.INSUFFICIENT_IDENTITY_EVIDENCE;
            evaluationStatus = IdentityEvaluationStatus.INSUFFICIENT_DATA;

            findings.add(ReferralIdentityFindingEntity.builder()
                    .referralId(submission.getId())
                    .companyId(effectiveCompanyId)
                    .relationshipType(IdentityRelationshipType.INSUFFICIENT_IDENTITY_EVIDENCE)
                    .detectionMethod(IdentityDetectionMethod.HEURISTIC_EXCLUSION)
                    .reasonCode("CANDIDATE_UNREGISTERED")
                    .title("Candidate Account Not Registered")
                    .explanation("Candidate has not yet registered an authenticated platform account. Full identity validation is deferred.")
                    .evidenceSource("SUBMISSION_PAYLOAD")
                    .evidenceReference("CandidateEmail:" + (submission.getCandidateEmail() != null ? extractDomain(submission.getCandidateEmail()) : "NONE"))
                    .verificationStatus(EvidenceVerificationStatus.UNAVAILABLE)
                    .matchConfidence(IdentityMatchConfidence.NONE)
                    .findingStatus(IdentityFindingStatus.ACTIVE)
                    .evidenceMetadata("{\"candidateUserId\":null}")
                    .detectedAt(LocalDateTime.now())
                    .build());
        } else if (candidateUser != null && !isSelfReferral && findings.isEmpty()) {
            primaryRelationship = IdentityRelationshipType.NO_SUPPORTED_MATCH;
            evaluationStatus = IdentityEvaluationStatus.COMPLETED;

            findings.add(ReferralIdentityFindingEntity.builder()
                    .referralId(submission.getId())
                    .companyId(effectiveCompanyId)
                    .relationshipType(IdentityRelationshipType.NO_SUPPORTED_MATCH)
                    .detectionMethod(IdentityDetectionMethod.HEURISTIC_EXCLUSION)
                    .reasonCode("DISTINCT_IDENTITY_VERIFIED")
                    .title("Distinct Identities Confirmed")
                    .explanation("Referrer and candidate accounts evaluated across all authoritative identifiers with zero collision.")
                    .evidenceSource("AUTH_USER_ACCOUNT")
                    .evidenceReference("ReferrerId:" + referrer.getId() + "_CandidateId:" + candidateUser.getId())
                    .verificationStatus(EvidenceVerificationStatus.VERIFIED)
                    .matchConfidence(IdentityMatchConfidence.CONFIRMED)
                    .findingStatus(IdentityFindingStatus.ACTIVE)
                    .evidenceMetadata("{\"status\":\"CLEAN\"}")
                    .detectedAt(LocalDateTime.now())
                    .build());
        }

        String evalRef = "RIE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String summary = buildEvaluationSummary(primaryRelationship, isSelfReferral, requiresHumanReview, findings);

        ReferralIdentityEvaluationEntity evaluation = ReferralIdentityEvaluationEntity.builder()
                .evaluationReference(evalRef)
                .referralId(submission.getId())
                .companyId(effectiveCompanyId)
                .referrerUserId(referrer.getId())
                .candidateUserId(candidateUser != null ? candidateUser.getId() : submission.getCandidateUserId())
                .primaryRelationship(primaryRelationship)
                .evaluationStatus(evaluationStatus)
                .isSelfReferral(isSelfReferral)
                .requiresHumanReview(requiresHumanReview)
                .detectionPolicyVersion(POLICY_VERSION)
                .evaluationSummary(summary)
                .idempotencyKey(request != null && request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .evaluatedByUserId(principal.getId())
                .evaluatedAt(LocalDateTime.now())
                .findings(new ArrayList<>())
                .build();

        for (ReferralIdentityFindingEntity f : findings) {
            f.setEvaluation(evaluation);
            evaluation.getFindings().add(f);
        }

        ReferralIdentityEvaluationEntity saved = identityEvaluationRepository.save(evaluation);

        // Optional Module 19 Risk Assessment Refresh
        boolean refreshRisk = request == null || request.getRefreshRiskAssessment() == null || Boolean.TRUE.equals(request.getRefreshRiskAssessment());
        if (refreshRisk) {
            try {
                riskAssessmentService.assessReferralRisk(
                        authentication,
                        effectiveCompanyId,
                        submission.getId(),
                        AssessReferralRiskRequest.builder()
                                .activityType("IDENTITY_EVALUATION")
                                .note("Identity relationship evaluated: " + primaryRelationship.name())
                                .build()
                );
            } catch (Exception ex) {
                log.warn("Module 19 risk assessment refresh deferred for referral #{}: {}", submission.getId(), ex.getMessage());
            }
        }

        // Audit Logging
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_IDENTITY_EVALUATED,
                "REFERRAL_IDENTITY_EVALUATION",
                saved.getId(),
                submission.getId(),
                submission.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Referral #" + submission.getId() + " identity evaluated: relationship=" + primaryRelationship + ", selfReferral=" + isSelfReferral,
                null,
                Map.of(
                        "evaluationReference", evalRef,
                        "primaryRelationship", primaryRelationship.name(),
                        "isSelfReferral", isSelfReferral,
                        "requiresHumanReview", requiresHumanReview,
                        "findingsCount", findings.size()
                ),
                null,
                request != null ? request.getIdempotencyKey() : null,
                "ReferralIdentityRelationshipService",
                Map.of(
                        "referralId", submission.getId(),
                        "evaluatorId", principal.getId()
                )
        );

        log.info("Completed identity evaluation {} for referral #{} (Company #{}, Relationship: {}, SelfReferral: {})",
                evalRef, submission.getId(), effectiveCompanyId, primaryRelationship, isSelfReferral);

        return toDto(saved, true);
    }

    // =========================================================================
    // 2. RETRIEVE EVALUATIONS & FINDINGS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ReferralIdentityEvaluationDto getLatestEvaluation(Authentication authentication, Long companyId, Long referralId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        ReferralIdentityEvaluationEntity eval = identityEvaluationRepository
                .findFirstByCompanyIdAndReferralIdOrderByEvaluatedAtDesc(effectiveCompanyId, referralId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "No identity evaluation found for referral #" + referralId + " in company #" + effectiveCompanyId));

        return toDto(eval, true);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralIdentityFindingDto> getIdentityFindings(
            Authentication authentication, Long companyId, Long referralId, Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        return identityFindingRepository
                .findByCompanyIdAndReferralIdOrderByDetectedAtDesc(effectiveCompanyId, referralId, pageable)
                .map(this::toFindingDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralIdentityFindingDto> getAdminIdentityFindings(
            Authentication authentication, Long companyId, IdentityRelationshipType relationshipType, Pageable pageable) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        if (!isPlatformAdmin && companyId == null) {
            throw new ReferralAccessDeniedException("Company context is required for identity findings inspection");
        }
        if (!isPlatformAdmin && !authorizationService.hasCompanyPermission(authentication, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId)) {
            throw new ReferralAccessDeniedException("Access denied for identity findings inspection");
        }

        if (companyId != null) {
            resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);
            if (relationshipType != null) {
                return identityFindingRepository.findByCompanyIdAndRelationshipTypeOrderByDetectedAtDesc(
                        companyId, relationshipType, pageable).map(this::toFindingDto);
            }
            return identityFindingRepository.findByCompanyIdOrderByDetectedAtDesc(companyId, pageable).map(this::toFindingDto);
        }

        tenantIsolationService.resolveTrustedPlatformContext(authentication);

        if (relationshipType != null) {
            return identityFindingRepository.findByRelationshipTypeOrderByDetectedAtDesc(relationshipType, pageable).map(this::toFindingDto);
        }

        return identityFindingRepository.findAll(pageable).map(this::toFindingDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralIdentitySummaryDto getCompanyIdentitySummary(Authentication authentication, Long companyId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        long total = identityEvaluationRepository.countByCompanyId(effectiveCompanyId);
        long selfReferrals = identityEvaluationRepository.countByCompanyIdAndIsSelfReferralTrue(effectiveCompanyId);
        long reviewsRequired = identityEvaluationRepository.countByCompanyIdAndRequiresHumanReviewTrue(effectiveCompanyId);
        long clean = identityEvaluationRepository.countByCompanyIdAndPrimaryRelationship(
                effectiveCompanyId, IdentityRelationshipType.NO_SUPPORTED_MATCH);
        long insufficient = identityEvaluationRepository.countByCompanyIdAndPrimaryRelationship(
                effectiveCompanyId, IdentityRelationshipType.INSUFFICIENT_IDENTITY_EVIDENCE);

        Map<String, Long> relationshipBreakdown = new LinkedHashMap<>();
        for (IdentityRelationshipType type : IdentityRelationshipType.values()) {
            long count = identityEvaluationRepository.countByCompanyIdAndPrimaryRelationship(effectiveCompanyId, type);
            if (count > 0) {
                relationshipBreakdown.put(type.name(), count);
            }
        }

        return ReferralIdentitySummaryDto.builder()
                .companyId(effectiveCompanyId)
                .totalEvaluations(total)
                .selfReferralsDetected(selfReferrals)
                .reviewsRequired(reviewsRequired)
                .cleanEvaluations(clean)
                .insufficientEvidenceCount(insufficient)
                .relationshipBreakdown(relationshipBreakdown)
                .build();
    }

    // =========================================================================
    // 3. HELPER METHODS
    // =========================================================================

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) return null;
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        return phone.replaceAll("[^0-9+]", "");
    }

    private String extractDomain(String email) {
        if (email == null || !email.contains("@")) return "UNKNOWN";
        return email.substring(email.indexOf("@") + 1).toLowerCase(Locale.ROOT);
    }

    private String buildEvaluationSummary(
            IdentityRelationshipType relationship, boolean isSelfReferral, boolean reviewRequired, List<ReferralIdentityFindingEntity> findings) {

        if (isSelfReferral) {
            return "Self-referral identified (" + relationship + "). Referrer and candidate share authoritative account credentials. Human investigation required.";
        }
        if (reviewRequired) {
            return "Potential identity overlap identified (" + relationship + "). Attribute collision detected; review recommended.";
        }
        if (relationship == IdentityRelationshipType.INSUFFICIENT_IDENTITY_EVIDENCE) {
            return "Candidate account not yet registered. Identity verification deferred until candidate authenticates.";
        }
        return "No identity overlap detected. Participants validated as distinct accounts across all supported verification sources.";
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null && !isPlatformAdmin) {
            effectiveCompanyId = tenantIsolationService.resolveTrustedTenantContext(authentication, null).getTenantId();
        }

        if (effectiveCompanyId == null) {
            throw new BadRequestException("Company context is required for identity relationship operation.");
        }

        // Establish the verified PostgreSQL transaction context before any identity-table access.
        tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);

        if (!isPlatformAdmin && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
            throw new ReferralAccessDeniedException(
                    "User lacks required permission " + permission + " for company #" + effectiveCompanyId);
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ReferralAccessDeniedException("Authenticated user principal required for identity relationship operations.");
        }
        return principal;
    }

    private ReferralIdentityEvaluationDto toDto(ReferralIdentityEvaluationEntity e, boolean includeFindings) {
        List<ReferralIdentityFindingDto> findingDtos = Collections.emptyList();
        if (includeFindings && e.getFindings() != null) {
            findingDtos = e.getFindings().stream().map(this::toFindingDto).toList();
        }

        return ReferralIdentityEvaluationDto.builder()
                .id(e.getId())
                .evaluationReference(e.getEvaluationReference())
                .referralId(e.getReferralId())
                .companyId(e.getCompanyId())
                .referrerUserId(e.getReferrerUserId())
                .candidateUserId(e.getCandidateUserId())
                .primaryRelationship(e.getPrimaryRelationship())
                .evaluationStatus(e.getEvaluationStatus())
                .isSelfReferral(e.getIsSelfReferral())
                .requiresHumanReview(e.getRequiresHumanReview())
                .detectionPolicyVersion(e.getDetectionPolicyVersion())
                .evaluationSummary(e.getEvaluationSummary())
                .idempotencyKey(e.getIdempotencyKey())
                .evaluatedByUserId(e.getEvaluatedByUserId())
                .evaluatedAt(e.getEvaluatedAt())
                .findings(findingDtos)
                .build();
    }

    private ReferralIdentityFindingDto toFindingDto(ReferralIdentityFindingEntity f) {
        return ReferralIdentityFindingDto.builder()
                .id(f.getId())
                .evaluationId(f.getEvaluation() != null ? f.getEvaluation().getId() : null)
                .referralId(f.getReferralId())
                .companyId(f.getCompanyId())
                .relationshipType(f.getRelationshipType())
                .detectionMethod(f.getDetectionMethod())
                .reasonCode(f.getReasonCode())
                .title(f.getTitle())
                .explanation(f.getExplanation())
                .evidenceSource(f.getEvidenceSource())
                .evidenceReference(f.getEvidenceReference())
                .verificationStatus(f.getVerificationStatus())
                .matchConfidence(f.getMatchConfidence())
                .findingStatus(f.getFindingStatus())
                .evidenceMetadata(f.getEvidenceMetadata())
                .detectedAt(f.getDetectedAt())
                .build();
    }
}

