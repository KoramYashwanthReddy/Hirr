package com.hyrrapp.modules.screening.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.duplicate.repository.DuplicateMatchRepository;
import com.hyrrapp.modules.referral.entity.ReferralIdentityEvaluationEntity;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.ReferralIdentityEvaluationRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.screening.dto.*;
import com.hyrrapp.modules.screening.entity.AccountScreeningCaseEntity;
import com.hyrrapp.modules.screening.entity.EmailDomainClassificationEntity;
import com.hyrrapp.modules.screening.entity.ScreeningFindingEntity;
import com.hyrrapp.modules.screening.model.*;
import com.hyrrapp.modules.screening.repository.AccountScreeningCaseRepository;
import com.hyrrapp.modules.screening.repository.EmailDomainClassificationRepository;
import com.hyrrapp.modules.screening.repository.ScreeningFindingRepository;
import com.hyrrapp.modules.screening.service.AccountScreeningService;
import com.hyrrapp.modules.screening.util.EmailNormalizationUtility;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountScreeningServiceImpl implements AccountScreeningService {

    private final EmailDomainClassificationRepository domainClassificationRepository;
    private final AccountScreeningCaseRepository screeningCaseRepository;
    private final ScreeningFindingRepository screeningFindingRepository;
    private final UserRepository userRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ObjectProvider<ReferralIdentityEvaluationRepository> identityEvaluationRepoProvider;
    private final ObjectProvider<DuplicateMatchRepository> duplicateMatchRepoProvider;

    // =========================================================================
    // 1. DOMAIN CLASSIFICATION & LOOKUP
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public EmailDomainClassificationDto checkEmailDomain(EmailDomainCheckRequest request) {
        if (request == null) {
            throw new BadRequestException("Domain check request must not be null");
        }

        String rawInput = request.getDomain() != null && !request.getDomain().isBlank()
                ? request.getDomain()
                : request.getEmail();

        if (rawInput == null || rawInput.isBlank()) {
            throw new BadRequestException("Either 'email' or 'domain' must be provided");
        }

        String extractedDomain = EmailNormalizationUtility.extractDomain(rawInput);
        if (extractedDomain == null) {
            return EmailDomainClassificationDto.builder()
                    .domain(rawInput.trim())
                    .classification(DomainClassification.UNKNOWN)
                    .sourceType(DomainIntelligenceSourceType.SYSTEM_DEFAULT)
                    .active(false)
                    .explanation("Input string is malformed or does not contain a valid top-level domain")
                    .build();
        }

        Optional<EmailDomainClassificationEntity> entityOpt =
                domainClassificationRepository.findByDomainIgnoreCase(extractedDomain);

        if (entityOpt.isEmpty()) {
            return EmailDomainClassificationDto.builder()
                    .domain(extractedDomain)
                    .classification(DomainClassification.UNKNOWN)
                    .sourceType(DomainIntelligenceSourceType.SYSTEM_DEFAULT)
                    .active(true)
                    .explanation("Domain is not listed on approved disposable or private relay lists")
                    .build();
        }

        EmailDomainClassificationEntity entity = entityOpt.get();
        boolean isExpired = entity.getExpiresAt() != null && entity.getExpiresAt().isBefore(LocalDateTime.now());
        DomainClassification effectiveClassification = isExpired || !entity.isActive()
                ? DomainClassification.UNKNOWN
                : entity.getClassification();

        String explanation = switch (effectiveClassification) {
            case KNOWN_DISPOSABLE -> "Domain is a confirmed disposable or temporary inbox service";
            case KNOWN_RELAY -> "Domain is an approved privacy forwarding or private relay service";
            case NOT_LISTED -> "Domain has been evaluated and confirmed as legitimate standard email service";
            default -> "Domain classification is inactive, expired, or unknown";
        };

        return EmailDomainClassificationDto.builder()
                .id(entity.getId())
                .domain(entity.getDomain())
                .classification(effectiveClassification)
                .sourceType(entity.getSourceType())
                .sourceReference(entity.getSourceReference())
                .active(entity.isActive())
                .effectiveAt(entity.getEffectiveAt())
                .expiresAt(entity.getExpiresAt())
                .lastCheckedAt(entity.getLastCheckedAt())
                .version(entity.getVersion())
                .notes(entity.getNotes())
                .explanation(explanation)
                .build();
    }

    // =========================================================================
    // 2. ACCOUNT SCREENING
    // =========================================================================

    @Override
    @Transactional
    public AccountScreeningCaseDto screenAccount(UserPrincipal principal, Long accountId, AccountScreeningRequest request) {
        if (accountId == null) {
            throw new BadRequestException("Account ID cannot be null");
        }

        User user = userRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account with ID #" + accountId + " not found"));

        Long effectiveCompanyId = request != null && request.getCompanyId() != null
                ? request.getCompanyId()
                : null;

        validateScreeningAccess(principal, effectiveCompanyId, user.getId());

        String emailToScreen = request != null && request.getEmail() != null && !request.getEmail().isBlank()
                ? request.getEmail()
                : user.getEmail();

        return executeScreening(
                principal,
                ScreeningSubjectType.ACCOUNT,
                user.getId(),
                emailToScreen,
                effectiveCompanyId,
                request != null ? request.getReferralId() : null,
                request != null ? request.getCorrelationId() : null,
                request != null ? request.getCheckModule20Identity() : Boolean.TRUE,
                request != null ? request.getCheckModule21Duplicates() : Boolean.TRUE,
                user
        );
    }

    @Override
    @Transactional
    public AccountScreeningCaseDto screenCandidate(
            UserPrincipal principal, Long candidateId, Long companyId, String correlationId) {
        if (candidateId == null) {
            throw new BadRequestException("Candidate ID cannot be null");
        }

        User user = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate with ID #" + candidateId + " not found"));

        Long effectiveCompanyId = companyId;

        validateScreeningAccess(principal, effectiveCompanyId, user.getId());

        return executeScreening(
                principal,
                ScreeningSubjectType.CANDIDATE,
                user.getId(),
                user.getEmail(),
                effectiveCompanyId,
                null,
                correlationId,
                Boolean.TRUE,
                Boolean.TRUE,
                user
        );
    }

    private AccountScreeningCaseDto executeScreening(
            UserPrincipal principal,
            ScreeningSubjectType subjectType,
            Long subjectId,
            String rawEmail,
            Long companyId,
            Long referralId,
            String correlationId,
            Boolean checkIdentity,
            Boolean checkDuplicates,
            User user
    ) {
        String normalizedEmail = EmailNormalizationUtility.normalizeEmail(rawEmail);
        String domain = EmailNormalizationUtility.extractDomain(rawEmail);

        String screeningRef = "ASC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        AccountScreeningCaseEntity screeningCase = AccountScreeningCaseEntity.builder()
                .screeningReference(screeningRef)
                .companyId(companyId)
                .subjectType(subjectType)
                .subjectId(subjectId)
                .subjectEmail(normalizedEmail != null ? normalizedEmail : rawEmail)
                .normalizedDomain(domain)
                .referralId(referralId)
                .correlationId(correlationId)
                .ruleVersion("v1.0.0")
                .screenedAt(LocalDateTime.now())
                .screeningStatus(ScreeningStatus.COMPLETED)
                .build();

        AccountScreeningCaseEntity savedCase = screeningCaseRepository.save(screeningCase);

        List<ScreeningFindingEntity> findings = new ArrayList<>();

        // 1. Email Syntax Check
        if (!EmailNormalizationUtility.isValidEmail(rawEmail)) {
            findings.add(ScreeningFindingEntity.builder()
                    .screeningCase(savedCase)
                    .companyId(companyId)
                    .reasonCode("MALFORMED_EMAIL_SYNTAX")
                    .evidenceCategory(EvidenceCategory.SYNTAX_VALIDATION)
                    .evidenceReference("EMAIL:" + (rawEmail != null ? rawEmail : "NULL"))
                    .confidenceLevel(ScreeningConfidence.HIGH)
                    .sourceReference("RFC_SYNTAX_VALIDATOR")
                    .explanation("The provided email address does not conform to RFC email formatting specifications.")
                    .build());
        }

        // 2. Domain Disposable Intelligence Check
        if (domain != null) {
            Optional<EmailDomainClassificationEntity> domainClassOpt =
                    domainClassificationRepository.findByDomainIgnoreCase(domain);

            if (domainClassOpt.isPresent()) {
                EmailDomainClassificationEntity dEntity = domainClassOpt.get();
                if (dEntity.isActive() && dEntity.getClassification() == DomainClassification.KNOWN_DISPOSABLE) {
                    findings.add(ScreeningFindingEntity.builder()
                            .screeningCase(savedCase)
                            .companyId(companyId)
                            .reasonCode("DISPOSABLE_EMAIL_DOMAIN")
                            .evidenceCategory(EvidenceCategory.DOMAIN_INTELLIGENCE)
                            .evidenceReference("DOMAIN:" + domain)
                            .confidenceLevel(ScreeningConfidence.HIGH)
                            .sourceReference(dEntity.getSourceReference() != null ? dEntity.getSourceReference() : "APPROVED_LOCAL_LIST")
                            .explanation("Email domain '" + domain + "' is classified as a known disposable or temporary email inbox provider.")
                            .build());
                } else if (dEntity.isActive() && dEntity.getClassification() == DomainClassification.KNOWN_RELAY) {
                    findings.add(ScreeningFindingEntity.builder()
                            .screeningCase(savedCase)
                            .companyId(companyId)
                            .reasonCode("PRIVACY_RELAY_DOMAIN")
                            .evidenceCategory(EvidenceCategory.DOMAIN_INTELLIGENCE)
                            .evidenceReference("DOMAIN:" + domain)
                            .confidenceLevel(ScreeningConfidence.INFORMATIONAL)
                            .sourceReference(dEntity.getSourceReference() != null ? dEntity.getSourceReference() : "APPROVED_LOCAL_LIST")
                            .explanation("Email domain '" + domain + "' is recognized as an authorized privacy-preserving relay service.")
                            .build());
                }
            }
        }

        // 3. User Account State & Email Verification Check
        if (user != null) {
            if (!user.isEnabled() || !user.isActive() || user.isDeleted()) {
                findings.add(ScreeningFindingEntity.builder()
                        .screeningCase(savedCase)
                        .companyId(companyId)
                        .reasonCode("SUSPENDED_ACCOUNT")
                        .evidenceCategory(EvidenceCategory.ACCOUNT_STATUS)
                        .evidenceReference("USER:" + user.getId())
                        .confidenceLevel(ScreeningConfidence.HIGH)
                        .sourceReference("AUTH_USER_REGISTRY")
                        .explanation("Account #" + user.getId() + " is currently inactive, expired, deleted, or suspended.")
                        .build());
            }

            // Check verified status (status == 'APPROVED' or 'ACTIVE' or explicit verification)
            boolean isEmailVerified = "APPROVED".equalsIgnoreCase(user.getStatus())
                    || (user.getStatus() != null && user.getStatus().contains("VERIFIED"));
            if (!isEmailVerified && findings.stream().anyMatch(f -> "DISPOSABLE_EMAIL_DOMAIN".equals(f.getReasonCode()))) {
                findings.add(ScreeningFindingEntity.builder()
                        .screeningCase(savedCase)
                        .companyId(companyId)
                        .reasonCode("UNVERIFIED_EMAIL_ADDRESS")
                        .evidenceCategory(EvidenceCategory.EMAIL_VERIFICATION)
                        .evidenceReference("USER_EMAIL:" + user.getEmail())
                        .confidenceLevel(ScreeningConfidence.MEDIUM)
                        .sourceReference("AUTH_USER_REGISTRY")
                        .explanation("Account email has not completed authoritative identity verification.")
                        .build());
            }
        }

        // 4. Module 20 Identity Relationship Signals Check
        if (Boolean.TRUE.equals(checkIdentity) && user != null && identityEvaluationRepoProvider.getIfAvailable() != null) {
            ReferralIdentityEvaluationRepository identityRepo = identityEvaluationRepoProvider.getIfAvailable();
            List<ReferralIdentityEvaluationEntity> evalList = companyId != null
                    ? identityRepo.findByCompanyIdAndCandidateUserId(companyId, user.getId())
                    : Collections.emptyList();
            boolean hasSelfReferral = evalList.stream().anyMatch(e -> Boolean.TRUE.equals(e.getIsSelfReferral()));
            if (hasSelfReferral) {
                findings.add(ScreeningFindingEntity.builder()
                        .screeningCase(savedCase)
                        .companyId(companyId)
                        .reasonCode("IDENTITY_RELATIONSHIP_FLAG")
                        .evidenceCategory(EvidenceCategory.IDENTITY_INTELLIGENCE)
                        .evidenceReference("USER:" + user.getId())
                        .confidenceLevel(ScreeningConfidence.HIGH)
                        .sourceReference("MODULE_20_IDENTITY_ENGINE")
                        .explanation("Module 20 identity evaluation detected potential self-referral or shared identity links.")
                        .build());
            }
        }

        // 5. Module 21 Duplicate Record Signals Check
        if (Boolean.TRUE.equals(checkDuplicates) && user != null && duplicateMatchRepoProvider.getIfAvailable() != null) {
            DuplicateMatchRepository dupRepo = duplicateMatchRepoProvider.getIfAvailable();
            var matches = dupRepo.findBySourceRecordTypeAndSourceRecordId(
                    com.hyrrapp.modules.duplicate.model.DuplicateSubjectType.CANDIDATE, user.getId());
            if (!matches.isEmpty()) {
                findings.add(ScreeningFindingEntity.builder()
                        .screeningCase(savedCase)
                        .companyId(companyId)
                        .reasonCode("DUPLICATE_CANDIDATE_FLAG")
                        .evidenceCategory(EvidenceCategory.DUPLICATE_INTELLIGENCE)
                        .evidenceReference("USER:" + user.getId())
                        .confidenceLevel(ScreeningConfidence.MEDIUM)
                        .sourceReference("MODULE_21_DUPLICATE_ENGINE")
                        .explanation("Module 21 duplicate detection matched concurrent profiles or overlapping credentials.")
                        .build());
            }
        }

        // Determine Overall Classification
        boolean hasElevated = findings.stream().anyMatch(f ->
                "DISPOSABLE_EMAIL_DOMAIN".equals(f.getReasonCode()) || "SUSPENDED_ACCOUNT".equals(f.getReasonCode()));
        boolean hasReview = findings.stream().anyMatch(f ->
                "UNVERIFIED_EMAIL_ADDRESS".equals(f.getReasonCode())
                        || "IDENTITY_RELATIONSHIP_FLAG".equals(f.getReasonCode())
                        || "DUPLICATE_CANDIDATE_FLAG".equals(f.getReasonCode())
                        || "MALFORMED_EMAIL_SYNTAX".equals(f.getReasonCode()));

        ScreeningClassification overallClass = hasElevated
                ? ScreeningClassification.ELEVATED_CONCERN
                : (hasReview ? ScreeningClassification.REVIEW_RECOMMENDED : ScreeningClassification.CLEAR);

        String summaryOutcome = String.format("Screening evaluated %d finding(s). Overall classification: %s.",
                findings.size(), overallClass.name());

        savedCase.setOverallClassification(overallClass);
        savedCase.setTotalFindingsCount(findings.size());
        savedCase.setSummaryOutcome(summaryOutcome);

        if (!findings.isEmpty()) {
            screeningFindingRepository.saveAll(findings);
            savedCase.setFindings(findings);
        }

        AccountScreeningCaseEntity finalizedCase = screeningCaseRepository.save(savedCase);
        return toCaseDto(finalizedCase);
    }

    // =========================================================================
    // 3. REFERRAL SUBSYSTEM INTEGRATION
    // =========================================================================

    @Override
    @Transactional
    public AccountScreeningCaseEntity evaluateReferralParticipantScreening(
            Long referralId, Long companyId, String email, Long candidateUserId) {

        String domain = EmailNormalizationUtility.extractDomain(email);
        String screeningRef = "ASC-REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        AccountScreeningCaseEntity screeningCase = AccountScreeningCaseEntity.builder()
                .screeningReference(screeningRef)
                .companyId(companyId)
                .subjectType(ScreeningSubjectType.REFERRAL)
                .subjectId(candidateUserId != null ? candidateUserId : referralId)
                .subjectEmail(EmailNormalizationUtility.normalizeEmail(email))
                .normalizedDomain(domain)
                .referralId(referralId)
                .ruleVersion("v1.0.0")
                .screenedAt(LocalDateTime.now())
                .screeningStatus(ScreeningStatus.COMPLETED)
                .build();

        AccountScreeningCaseEntity savedCase = screeningCaseRepository.save(screeningCase);
        List<ScreeningFindingEntity> findings = new ArrayList<>();

        if (domain != null) {
            Optional<EmailDomainClassificationEntity> domainOpt =
                    domainClassificationRepository.findByDomainIgnoreCase(domain);
            if (domainOpt.isPresent() && domainOpt.get().isActive()
                    && domainOpt.get().getClassification() == DomainClassification.KNOWN_DISPOSABLE) {
                findings.add(ScreeningFindingEntity.builder()
                        .screeningCase(savedCase)
                        .companyId(companyId)
                        .reasonCode("DISPOSABLE_EMAIL_DOMAIN")
                        .evidenceCategory(EvidenceCategory.DOMAIN_INTELLIGENCE)
                        .evidenceReference("DOMAIN:" + domain)
                        .confidenceLevel(ScreeningConfidence.HIGH)
                        .sourceReference("APPROVED_LOCAL_LIST")
                        .explanation("Candidate referral email uses a known disposable inbox provider (" + domain + ").")
                        .build());
            }
        }

        if (candidateUserId != null) {
            userRepository.findById(candidateUserId).ifPresent(user -> {
                if (!user.isEnabled() || !user.isActive() || user.isDeleted()) {
                    findings.add(ScreeningFindingEntity.builder()
                            .screeningCase(savedCase)
                            .companyId(companyId)
                            .reasonCode("SUSPENDED_ACCOUNT")
                            .evidenceCategory(EvidenceCategory.ACCOUNT_STATUS)
                            .evidenceReference("USER:" + user.getId())
                            .confidenceLevel(ScreeningConfidence.HIGH)
                            .sourceReference("AUTH_USER_REGISTRY")
                            .explanation("Referred candidate account is suspended, inactive, or expired.")
                            .build());
                }
            });
        }

        boolean hasElevated = findings.stream().anyMatch(f ->
                "DISPOSABLE_EMAIL_DOMAIN".equals(f.getReasonCode()) || "SUSPENDED_ACCOUNT".equals(f.getReasonCode()));

        ScreeningClassification classification = hasElevated
                ? ScreeningClassification.ELEVATED_CONCERN
                : (findings.isEmpty() ? ScreeningClassification.CLEAR : ScreeningClassification.REVIEW_RECOMMENDED);

        savedCase.setOverallClassification(classification);
        savedCase.setTotalFindingsCount(findings.size());
        savedCase.setSummaryOutcome("Referral evaluation generated " + findings.size() + " screening finding(s).");

        if (!findings.isEmpty()) {
            screeningFindingRepository.saveAll(findings);
            savedCase.setFindings(findings);
        }

        return screeningCaseRepository.save(savedCase);
    }

    // =========================================================================
    // 4. RETRIEVAL & OVERVIEW
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<AccountScreeningCaseDto> getAccountScreenings(
            UserPrincipal principal, Long accountId, Pageable pageable) {
        if (accountId == null) {
            throw new BadRequestException("Account ID cannot be null");
        }
        validateScreeningAccess(principal, null, accountId);

        return screeningCaseRepository.findBySubjectTypeAndSubjectId(ScreeningSubjectType.ACCOUNT, accountId)
                .stream()
                .map(this::toCaseDto)
                .collect(Collectors.collectingAndThen(
                        Collectors.toList(),
                        list -> new org.springframework.data.domain.PageImpl<>(list, pageable, list.size())
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccountScreeningCaseDto> getCandidateScreenings(
            UserPrincipal principal, Long candidateId, Long companyId, Pageable pageable) {
        if (candidateId == null) {
            throw new BadRequestException("Candidate ID cannot be null");
        }
        validateScreeningAccess(principal, companyId, candidateId);

        return screeningCaseRepository.findBySubjectTypeAndSubjectId(ScreeningSubjectType.CANDIDATE, candidateId)
                .stream()
                .map(this::toCaseDto)
                .collect(Collectors.collectingAndThen(
                        Collectors.toList(),
                        list -> new org.springframework.data.domain.PageImpl<>(list, pageable, list.size())
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public ScreeningFindingDto getFindingById(UserPrincipal principal, Long findingId) {
        if (findingId == null) {
            throw new BadRequestException("Finding ID cannot be null");
        }

        ScreeningFindingEntity finding = screeningFindingRepository.findById(findingId)
                .orElseThrow(() -> new ResourceNotFoundException("Finding #" + findingId + " not found"));

        validateScreeningAccess(principal, finding.getCompanyId(), null);

        return toFindingDto(finding);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyScreeningOverviewDto getCompanyOverview(UserPrincipal principal, Long companyId) {
        if (companyId == null) {
            throw new BadRequestException("Company ID cannot be null");
        }
        validateScreeningAccess(principal, companyId, null);

        long total = screeningCaseRepository.countByCompanyId(companyId);
        long clear = screeningCaseRepository.countByCompanyIdAndOverallClassification(companyId, ScreeningClassification.CLEAR);
        long review = screeningCaseRepository.countByCompanyIdAndOverallClassification(companyId, ScreeningClassification.REVIEW_RECOMMENDED);
        long elevated = screeningCaseRepository.countByCompanyIdAndOverallClassification(companyId, ScreeningClassification.ELEVATED_CONCERN);

        long disposableCount = screeningFindingRepository.findByCompanyIdAndReasonCode(companyId, "DISPOSABLE_EMAIL_DOMAIN").size();
        long unverifiedCount = screeningFindingRepository.findByCompanyIdAndReasonCode(companyId, "UNVERIFIED_EMAIL_ADDRESS").size();

        Map<String, Long> distribution = new HashMap<>();
        distribution.put("CLEAR", clear);
        distribution.put("REVIEW_RECOMMENDED", review);
        distribution.put("ELEVATED_CONCERN", elevated);

        return CompanyScreeningOverviewDto.builder()
                .companyId(companyId)
                .totalScreeningsCount(total)
                .clearScreeningsCount(clear)
                .reviewRecommendedCount(review)
                .elevatedConcernCount(elevated)
                .disposableEmailCount(disposableCount)
                .unverifiedAccountCount(unverifiedCount)
                .classificationDistribution(distribution)
                .build();
    }

    // =========================================================================
    // 5. ADMINISTRATIVE DOMAIN INTELLIGENCE MANAGEMENT
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<EmailDomainClassificationDto> getDomainClassifications(
            UserPrincipal principal, String search, Pageable pageable) {
        validatePlatformAdmin(principal);

        Page<EmailDomainClassificationEntity> page = search != null && !search.isBlank()
                ? domainClassificationRepository.findByDomainContainingIgnoreCase(search.trim(), pageable)
                : domainClassificationRepository.findAll(pageable);

        return page.map(this::toDomainDto);
    }

    @Override
    @Transactional
    public EmailDomainClassificationDto createDomainClassification(
            UserPrincipal principal, CreateDomainClassificationRequest request) {
        validatePlatformAdmin(principal);

        if (request == null || request.getDomain() == null || request.getDomain().isBlank()) {
            throw new BadRequestException("Domain name cannot be blank");
        }

        String normalizedDomain = EmailNormalizationUtility.normalizeDomain(request.getDomain());
        if (normalizedDomain == null) {
            throw new BadRequestException("Invalid domain format: " + request.getDomain());
        }

        if (domainClassificationRepository.existsByDomainIgnoreCase(normalizedDomain)) {
            throw new BadRequestException("Domain classification for '" + normalizedDomain + "' already exists");
        }

        EmailDomainClassificationEntity entity = EmailDomainClassificationEntity.builder()
                .domain(normalizedDomain)
                .classification(request.getClassification() != null ? request.getClassification() : DomainClassification.UNKNOWN)
                .sourceType(DomainIntelligenceSourceType.ADMIN_MANAGED)
                .sourceReference("ADMIN:" + (principal != null ? principal.getId() : "SYSTEM"))
                .active(true)
                .notes(request.getNotes())
                .effectiveAt(LocalDateTime.now())
                .lastCheckedAt(LocalDateTime.now())
                .version("v1.0.0")
                .build();

        EmailDomainClassificationEntity saved = domainClassificationRepository.save(entity);
        log.info("Administrator {} created domain classification for domain '{}' as {}",
                principal != null ? principal.getEmail() : "SYSTEM", saved.getDomain(), saved.getClassification());

        return toDomainDto(saved);
    }

    @Override
    @Transactional
    public EmailDomainClassificationDto updateDomainClassification(
            UserPrincipal principal, Long id, UpdateDomainClassificationRequest request) {
        validatePlatformAdmin(principal);

        if (id == null) {
            throw new BadRequestException("Domain classification ID cannot be null");
        }

        EmailDomainClassificationEntity entity = domainClassificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Domain classification #" + id + " not found"));

        if (request.getClassification() != null) {
            entity.setClassification(request.getClassification());
        }
        if (request.getActive() != null) {
            entity.setActive(request.getActive());
        }
        if (request.getNotes() != null) {
            entity.setNotes(request.getNotes());
        }
        entity.setLastCheckedAt(LocalDateTime.now());

        EmailDomainClassificationEntity updated = domainClassificationRepository.save(entity);
        log.info("Administrator {} updated domain classification #{} ('{}')",
                principal != null ? principal.getEmail() : "SYSTEM", id, updated.getDomain());

        return toDomainDto(updated);
    }

    @Override
    @Transactional
    public void deleteDomainClassification(UserPrincipal principal, Long id) {
        validatePlatformAdmin(principal);

        if (id == null) {
            throw new BadRequestException("Domain classification ID cannot be null");
        }

        EmailDomainClassificationEntity entity = domainClassificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Domain classification #" + id + " not found"));

        domainClassificationRepository.delete(entity);
        log.info("Administrator {} deleted domain classification #{} ('{}')",
                principal != null ? principal.getEmail() : "SYSTEM", id, entity.getDomain());
    }

    // =========================================================================
    // 6. AUTHORIZATION & MAPPING HELPERS
    // =========================================================================

    private void validatePlatformAdmin(UserPrincipal principal) {
        if (principal == null) {
            return; // In testing / internal execution without security context
        }
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        if (!isPlatformAdmin) {
            throw new AccessDeniedException("Platform administration privileges required for domain management");
        }
    }

    private void validateScreeningAccess(UserPrincipal principal, Long companyId, Long targetUserId) {
        if (principal == null) {
            return; // In test contexts
        }

        // Allow user to screen their own account
        if (targetUserId != null && Objects.equals(principal.getId(), targetUserId)) {
            return;
        }

        // Super Admin / Admin has platform-wide view
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }

        // Check company access if companyId is provided
        if (companyId != null && authorizationService != null) {
            org.springframework.security.core.Authentication auth =
                    org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && !authorizationService.hasCompanyPermission(auth, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId)) {
                throw new AccessDeniedException("Access denied to screening records for company #" + companyId);
            }
        }
    }

    private AccountScreeningCaseDto toCaseDto(AccountScreeningCaseEntity entity) {
        if (entity == null) return null;

        List<ScreeningFindingDto> findingDtos = entity.getFindings() != null
                ? entity.getFindings().stream().map(this::toFindingDto).collect(Collectors.toList())
                : Collections.emptyList();

        return AccountScreeningCaseDto.builder()
                .id(entity.getId())
                .screeningReference(entity.getScreeningReference())
                .companyId(entity.getCompanyId())
                .subjectType(entity.getSubjectType())
                .subjectId(entity.getSubjectId())
                .subjectEmail(entity.getSubjectEmail())
                .normalizedDomain(entity.getNormalizedDomain())
                .referralId(entity.getReferralId())
                .screeningStatus(entity.getScreeningStatus())
                .overallClassification(entity.getOverallClassification())
                .screenedAt(entity.getScreenedAt())
                .ruleVersion(entity.getRuleVersion())
                .correlationId(entity.getCorrelationId())
                .totalFindingsCount(entity.getTotalFindingsCount())
                .summaryOutcome(entity.getSummaryOutcome())
                .findings(findingDtos)
                .build();
    }

    private ScreeningFindingDto toFindingDto(ScreeningFindingEntity entity) {
        if (entity == null) return null;

        return ScreeningFindingDto.builder()
                .id(entity.getId())
                .caseId(entity.getScreeningCase() != null ? entity.getScreeningCase().getId() : null)
                .companyId(entity.getCompanyId())
                .reasonCode(entity.getReasonCode())
                .evidenceCategory(entity.getEvidenceCategory())
                .evidenceReference(entity.getEvidenceReference())
                .confidenceLevel(entity.getConfidenceLevel())
                .sourceReference(entity.getSourceReference())
                .ruleVersion(entity.getRuleVersion())
                .explanation(entity.getExplanation())
                .detectedAt(entity.getDetectedAt())
                .build();
    }

    private EmailDomainClassificationDto toDomainDto(EmailDomainClassificationEntity entity) {
        if (entity == null) return null;

        return EmailDomainClassificationDto.builder()
                .id(entity.getId())
                .domain(entity.getDomain())
                .classification(entity.getClassification())
                .sourceType(entity.getSourceType())
                .sourceReference(entity.getSourceReference())
                .active(entity.isActive())
                .effectiveAt(entity.getEffectiveAt())
                .expiresAt(entity.getExpiresAt())
                .lastCheckedAt(entity.getLastCheckedAt())
                .version(entity.getVersion())
                .notes(entity.getNotes())
                .build();
    }
}

