package com.hyrrapp.modules.referral.tax.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.tax.dto.*;
import com.hyrrapp.modules.referral.tax.entity.*;
import com.hyrrapp.modules.referral.tax.enums.*;
import com.hyrrapp.modules.referral.tax.repository.*;
import com.hyrrapp.modules.referral.tax.service.ReferralTaxComplianceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralTaxComplianceServiceImpl implements ReferralTaxComplianceService {

    private final ReferralTaxPolicyRepository taxPolicyRepository;
    private final ReferralTaxPolicyVersionRepository taxPolicyVersionRepository;
    private final RecipientTaxProfileRepository recipientTaxProfileRepository;
    private final ReferralRewardTaxClassificationRepository classificationRepository;
    private final ReferralTaxAuditLogRepository auditLogRepository;
    private final CurrencyPrecisionService currencyPrecisionService;
    private final DomainEventPublisher eventPublisher;

    // ── Policy Management ──

    @Override
    @Transactional
    public TaxPolicyDto createDraftPolicy(Long companyId, CreateTaxPolicyRequest request, Long actorUserId) {
        log.info("Creating draft referral tax policy: companyId={}, code={}", companyId, request.getPolicyCode());

        Optional<ReferralTaxPolicyEntity> existing = taxPolicyRepository.findByCompanyIdAndPolicyCode(companyId, request.getPolicyCode());
        if (existing.isPresent()) {
            throw new BusinessException(ErrorCode.TAX_POLICY_ALREADY_ACTIVE, "Policy with code " + request.getPolicyCode() + " already exists for company");
        }

        String currency = request.getCurrency() != null ? request.getCurrency().toUpperCase() : "USD";
        currencyPrecisionService.validateSupportedCurrency(currency);

        ReferralTaxPolicyEntity policy = ReferralTaxPolicyEntity.builder()
                .companyId(companyId)
                .policyCode(request.getPolicyCode().trim().toUpperCase())
                .policyName(request.getPolicyName().trim())
                .description(request.getDescription())
                .jurisdiction(request.getJurisdiction().trim().toUpperCase())
                .recipientCategory(request.getRecipientCategory())
                .rewardCategory(request.getRewardCategory())
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveUntil(request.getEffectiveUntil())
                .status(TaxPolicyStatus.DRAFT)
                .currentVersion(1)
                .calculationMethod(request.getCalculationMethod())
                .ratePercentage(request.getRatePercentage() != null ? request.getRatePercentage() : BigDecimal.ZERO)
                .flatAmount(request.getFlatAmount() != null ? request.getFlatAmount() : BigDecimal.ZERO)
                .withholdingBaseType(request.getWithholdingBaseType())
                .thresholdAmount(request.getThresholdAmount() != null ? request.getThresholdAmount() : BigDecimal.ZERO)
                .minWithholdingAmount(request.getMinWithholdingAmount())
                .maxWithholdingAmount(request.getMaxWithholdingAmount())
                .requiresTaxDocumentation(Boolean.TRUE.equals(request.getRequiresTaxDocumentation()))
                .requiredDocumentationType(request.getRequiredDocumentationType() != null ? request.getRequiredDocumentationType() : TaxDocumentationType.NONE)
                .currency(currency)
                .createdByUserId(actorUserId)
                .build();

        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);
        archivePolicyVersion(saved, "Initial draft creation", actorUserId);
        recordAuditLog(companyId, EventType.TAX_POLICY_CREATED.name(), "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, "Draft policy created");

        publishDomainEvent(EventType.TAX_POLICY_CREATED, companyId, "TAX_POLICY", saved.getId(), Map.of(
                "policyId", saved.getId(),
                "policyCode", saved.getPolicyCode(),
                "version", saved.getCurrentVersion()
        ));

        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public TaxPolicyDto updateDraftPolicy(Long companyId, Long policyId, UpdateTaxPolicyRequest request, Long actorUserId) {
        ReferralTaxPolicyEntity policy = getPolicyEntity(companyId, policyId);
        if (policy.getStatus() == TaxPolicyStatus.RETIRED) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Retired policy cannot be modified");
        }

        if (request.getPolicyName() != null) policy.setPolicyName(request.getPolicyName().trim());
        if (request.getDescription() != null) policy.setDescription(request.getDescription());
        if (request.getJurisdiction() != null) policy.setJurisdiction(request.getJurisdiction().trim().toUpperCase());
        if (request.getRecipientCategory() != null) policy.setRecipientCategory(request.getRecipientCategory());
        if (request.getRewardCategory() != null) policy.setRewardCategory(request.getRewardCategory());
        if (request.getEffectiveFrom() != null) policy.setEffectiveFrom(request.getEffectiveFrom());
        if (request.getEffectiveUntil() != null) policy.setEffectiveUntil(request.getEffectiveUntil());
        if (request.getCalculationMethod() != null) policy.setCalculationMethod(request.getCalculationMethod());
        if (request.getRatePercentage() != null) policy.setRatePercentage(request.getRatePercentage());
        if (request.getFlatAmount() != null) policy.setFlatAmount(request.getFlatAmount());
        if (request.getWithholdingBaseType() != null) policy.setWithholdingBaseType(request.getWithholdingBaseType());
        if (request.getThresholdAmount() != null) policy.setThresholdAmount(request.getThresholdAmount());
        if (request.getMinWithholdingAmount() != null) policy.setMinWithholdingAmount(request.getMinWithholdingAmount());
        if (request.getMaxWithholdingAmount() != null) policy.setMaxWithholdingAmount(request.getMaxWithholdingAmount());
        if (request.getRequiresTaxDocumentation() != null) policy.setRequiresTaxDocumentation(request.getRequiresTaxDocumentation());
        if (request.getRequiredDocumentationType() != null) policy.setRequiredDocumentationType(request.getRequiredDocumentationType());
        if (request.getCurrency() != null) {
            String cur = request.getCurrency().trim().toUpperCase();
            currencyPrecisionService.validateSupportedCurrency(cur);
            policy.setCurrency(cur);
        }

        policy.setCurrentVersion(policy.getCurrentVersion() + 1);
        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);

        archivePolicyVersion(saved, request.getChangeReason(), actorUserId);
        recordAuditLog(companyId, EventType.TAX_POLICY_UPDATED.name(), "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, request.getChangeReason());

        publishDomainEvent(EventType.TAX_POLICY_UPDATED, companyId, "TAX_POLICY", saved.getId(), Map.of(
                "policyId", saved.getId(),
                "policyCode", saved.getPolicyCode(),
                "version", saved.getCurrentVersion()
        ));

        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public TaxPolicyDto submitPolicyForReview(Long companyId, Long policyId, Long actorUserId) {
        ReferralTaxPolicyEntity policy = getPolicyEntity(companyId, policyId);
        if (policy.getStatus() != TaxPolicyStatus.DRAFT) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Only DRAFT policy can be submitted for review");
        }
        policy.setStatus(TaxPolicyStatus.UNDER_REVIEW);
        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);
        recordAuditLog(companyId, "TAX_POLICY_SUBMITTED_FOR_REVIEW", "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, "Submitted for review");
        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public TaxPolicyDto approvePolicy(Long companyId, Long policyId, Long actorUserId) {
        ReferralTaxPolicyEntity policy = getPolicyEntity(companyId, policyId);
        if (policy.getStatus() != TaxPolicyStatus.UNDER_REVIEW && policy.getStatus() != TaxPolicyStatus.DRAFT) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Policy must be DRAFT or UNDER_REVIEW to approve");
        }
        policy.setStatus(TaxPolicyStatus.APPROVED);
        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);
        recordAuditLog(companyId, "TAX_POLICY_APPROVED", "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, "Approved by compliance");
        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public TaxPolicyDto publishPolicy(Long companyId, Long policyId, Long actorUserId) {
        ReferralTaxPolicyEntity policy = getPolicyEntity(companyId, policyId);
        if (policy.getStatus() != TaxPolicyStatus.APPROVED && policy.getStatus() != TaxPolicyStatus.DRAFT) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Policy must be APPROVED to publish");
        }

        policy.setStatus(TaxPolicyStatus.ACTIVE);
        policy.setPublishedByUserId(actorUserId);
        policy.setPublishedAt(LocalDateTime.now());
        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);

        recordAuditLog(companyId, EventType.TAX_POLICY_PUBLISHED.name(), "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, "Policy published and active");
        publishDomainEvent(EventType.TAX_POLICY_PUBLISHED, companyId, "TAX_POLICY", saved.getId(), Map.of(
                "policyId", saved.getId(),
                "policyCode", saved.getPolicyCode(),
                "version", saved.getCurrentVersion()
        ));

        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public TaxPolicyDto suspendPolicy(Long companyId, Long policyId, String reason, Long actorUserId) {
        ReferralTaxPolicyEntity policy = getPolicyEntity(companyId, policyId);
        policy.setStatus(TaxPolicyStatus.SUSPENDED);
        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);

        recordAuditLog(companyId, EventType.TAX_POLICY_SUSPENDED.name(), "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, reason);
        publishDomainEvent(EventType.TAX_POLICY_SUSPENDED, companyId, "TAX_POLICY", saved.getId(), Map.of(
                "policyId", saved.getId(),
                "policyCode", saved.getPolicyCode(),
                "reason", reason != null ? reason : ""
        ));

        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public TaxPolicyDto retirePolicy(Long companyId, Long policyId, String reason, Long actorUserId) {
        ReferralTaxPolicyEntity policy = getPolicyEntity(companyId, policyId);
        policy.setStatus(TaxPolicyStatus.RETIRED);
        ReferralTaxPolicyEntity saved = taxPolicyRepository.save(policy);

        recordAuditLog(companyId, "TAX_POLICY_RETIRED", "TAX_POLICY", saved.getPolicyCode(), saved.getId(), saved.getCurrentVersion(), actorUserId, reason);
        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TaxPolicyDto getPolicyById(Long companyId, Long policyId) {
        return mapToPolicyDto(getPolicyEntity(companyId, policyId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaxPolicyVersionDto> getPolicyVersions(Long companyId, Long policyId) {
        getPolicyEntity(companyId, policyId); // security assertion
        return taxPolicyVersionRepository.findByPolicyIdOrderByVersionNumberDesc(policyId).stream()
                .map(this::mapToVersionDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TaxPolicyDto> getPolicies(Long companyId, Pageable pageable) {
        return taxPolicyRepository.findByCompanyId(companyId, pageable).map(this::mapToPolicyDto);
    }

    // ── Recipient Tax Profiles ──

    @Override
    @Transactional(readOnly = true)
    public RecipientTaxProfileDto getRecipientTaxProfile(Long companyId, Long recipientUserId) {
        RecipientTaxProfileEntity profile = recipientTaxProfileRepository.findByUserIdAndCompanyId(recipientUserId, companyId)
                .or(() -> recipientTaxProfileRepository.findFirstByUserIdOrderByUpdatedAtDesc(recipientUserId))
                .orElse(null);

        return profile != null ? mapToProfileDto(profile) : null;
    }

    @Override
    @Transactional
    public RecipientTaxProfileDto updateRecipientTaxProfile(Long companyId, Long recipientUserId, UpdateRecipientTaxProfileRequest request, Long actorUserId) {
        log.info("Updating recipient tax profile: companyId={}, userId={}", companyId, recipientUserId);

        RecipientTaxProfileEntity profile = recipientTaxProfileRepository.findByUserIdAndCompanyId(recipientUserId, companyId)
                .orElseGet(() -> RecipientTaxProfileEntity.builder()
                        .companyId(companyId)
                        .userId(recipientUserId)
                        .build());

        profile.setRecipientCategory(request.getRecipientCategory());
        profile.setTaxResidencyCountry(request.getTaxResidencyCountry().trim().toUpperCase());
        if (request.getTaxIdProvided() != null) profile.setTaxIdProvided(request.getTaxIdProvided());
        if (request.getTaxIdMasked() != null) profile.setTaxIdMasked(request.getTaxIdMasked().trim());
        if (request.getDocumentationStatus() != null) profile.setDocumentationStatus(request.getDocumentationStatus());
        if (request.getDocumentationType() != null) profile.setDocumentationType(request.getDocumentationType());
        if (request.getDocumentationReference() != null) profile.setDocumentationReference(request.getDocumentationReference());
        if (request.getVerificationNotes() != null) profile.setVerificationNotes(request.getVerificationNotes());

        RecipientTaxProfileEntity saved = recipientTaxProfileRepository.save(profile);
        recordAuditLog(companyId, EventType.RECIPIENT_TAX_PROFILE_UPDATED.name(), "RECIPIENT_PROFILE", "USER-" + recipientUserId, null, null, actorUserId, "Recipient tax profile updated");

        publishDomainEvent(EventType.RECIPIENT_TAX_PROFILE_UPDATED, companyId, "RECIPIENT_PROFILE", saved.getId(), Map.of(
                "userId", recipientUserId,
                "documentationStatus", saved.getDocumentationStatus().name()
        ));

        return mapToProfileDto(saved);
    }

    @Override
    @Transactional
    public RecipientTaxProfileDto verifyRecipientTaxDocumentation(Long companyId, Long recipientUserId, Long actorUserId, String notes) {
        RecipientTaxProfileEntity profile = recipientTaxProfileRepository.findByUserIdAndCompanyId(recipientUserId, companyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MISSING_TAX_DOCUMENTATION, "No tax profile exists for recipient " + recipientUserId));

        profile.setDocumentationStatus(TaxDocumentationStatus.VERIFIED);
        profile.setVerifiedAt(LocalDateTime.now());
        profile.setVerifiedByUserId(actorUserId);
        if (notes != null) profile.setVerificationNotes(notes);

        RecipientTaxProfileEntity saved = recipientTaxProfileRepository.save(profile);
        recordAuditLog(companyId, "RECIPIENT_TAX_DOC_VERIFIED", "RECIPIENT_PROFILE", "USER-" + recipientUserId, null, null, actorUserId, "Tax documentation verified: " + notes);
        return mapToProfileDto(saved);
    }

    // ── Classification & Withholding ──

    @Override
    @Transactional
    public RewardTaxClassificationDto classifyRewardTax(ClassifyRewardTaxRequest request, Long actorUserId) {
        log.info("Classifying reward tax: companyId={}, obligation={}", request.getCompanyId(), request.getRewardObligationReference());

        // Idempotency check: if already classified, return existing
        Optional<ReferralRewardTaxClassificationEntity> existing = classificationRepository.findByRewardObligationReference(request.getRewardObligationReference());
        if (existing.isPresent()) {
            log.info("Reward obligation {} already classified with reference {}", request.getRewardObligationReference(), existing.get().getClassificationReference());
            return mapToClassificationDto(existing.get());
        }

        String currency = request.getCurrency().trim().toUpperCase();
        currencyPrecisionService.validateSupportedCurrency(currency);
        currencyPrecisionService.validateInputPrecision(request.getGrossRewardAmount(), currency);

        BigDecimal grossReward = request.getGrossRewardAmount();
        BigDecimal platformCommission = request.getPlatformCommissionAmount() != null ? request.getPlatformCommissionAmount() : BigDecimal.ZERO;
        LocalDateTime evalDate = request.getEvaluationDate() != null ? request.getEvaluationDate() : LocalDateTime.now();
        RewardTaxCategory rewardCat = request.getRewardCategory() != null ? request.getRewardCategory() : RewardTaxCategory.BOUNTY;

        // Fetch recipient tax profile
        RecipientTaxProfileEntity taxProfile = recipientTaxProfileRepository.findByUserIdAndCompanyId(request.getRecipientUserId(), request.getCompanyId())
                .or(() -> recipientTaxProfileRepository.findFirstByUserIdOrderByUpdatedAtDesc(request.getRecipientUserId()))
                .orElse(null);

        String jurisdiction = taxProfile != null && taxProfile.getTaxResidencyCountry() != null ? taxProfile.getTaxResidencyCountry() : "GLOBAL";
        RecipientTaxCategory recipCat = taxProfile != null ? taxProfile.getRecipientCategory() : RecipientTaxCategory.INDIVIDUAL;

        // Find applicable active policy
        List<ReferralTaxPolicyEntity> candidates = taxPolicyRepository.findApplicableActivePolicies(
                request.getCompanyId(),
                TaxPolicyStatus.ACTIVE,
                jurisdiction,
                evalDate
        );

        ReferralTaxPolicyEntity matchedPolicy = candidates.stream()
                .filter(p -> p.getRecipientCategory() == RecipientTaxCategory.ANY || p.getRecipientCategory() == recipCat)
                .filter(p -> p.getRewardCategory() == RewardTaxCategory.ANY || p.getRewardCategory() == rewardCat)
                .findFirst()
                .orElse(null);

        // Fallback: check GLOBAL jurisdiction if specific jurisdiction has no match
        if (matchedPolicy == null && !"GLOBAL".equalsIgnoreCase(jurisdiction)) {
            List<ReferralTaxPolicyEntity> globalCandidates = taxPolicyRepository.findApplicableActivePolicies(
                    request.getCompanyId(),
                    TaxPolicyStatus.ACTIVE,
                    "GLOBAL",
                    evalDate
            );
            matchedPolicy = globalCandidates.stream()
                    .filter(p -> p.getRecipientCategory() == RecipientTaxCategory.ANY || p.getRecipientCategory() == recipCat)
                    .filter(p -> p.getRewardCategory() == RewardTaxCategory.ANY || p.getRewardCategory() == rewardCat)
                    .findFirst()
                    .orElse(null);
        }

        String classificationRef = "TAX-CLS-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        // INVARIANT: Missing information or no policy MUST NOT silently default to zero withholding.
        if (matchedPolicy == null) {
            log.warn("No applicable tax policy found for company={}, jurisdiction={}, recipient={}", request.getCompanyId(), jurisdiction, recipCat);
            ReferralRewardTaxClassificationEntity pendingCls = ReferralRewardTaxClassificationEntity.builder()
                    .classificationReference(classificationRef)
                    .companyId(request.getCompanyId())
                    .campaignId(request.getCampaignId())
                    .referralId(request.getReferralId())
                    .applicationId(request.getApplicationId())
                    .recipientUserId(request.getRecipientUserId())
                    .rewardObligationReference(request.getRewardObligationReference())
                    .classificationStatus(TaxClassificationStatus.REVIEW_REQUIRED)
                    .grossRewardAmount(grossReward)
                    .platformCommissionAmount(platformCommission)
                    .taxableBaseAmount(grossReward)
                    .withholdingRate(BigDecimal.ZERO)
                    .withholdingAmount(BigDecimal.ZERO)
                    .netPayableRewardAmount(grossReward.subtract(platformCommission).max(BigDecimal.ZERO))
                    .currency(currency)
                    .missingRequirements("NO_APPLICABLE_TAX_POLICY: Jurisdiction=" + jurisdiction + ", Category=" + recipCat)
                    .complianceNotes("Blocked: Requires manual tax compliance review before reward clearance")
                    .classifiedAt(LocalDateTime.now())
                    .build();

            ReferralRewardTaxClassificationEntity saved = classificationRepository.save(pendingCls);
            recordAuditLog(request.getCompanyId(), EventType.REWARD_TAX_COMPLIANCE_BLOCKED.name(), "REWARD_CLASSIFICATION", classificationRef, null, null, actorUserId, "Review required: No applicable policy");
            publishDomainEvent(EventType.REWARD_TAX_COMPLIANCE_BLOCKED, request.getCompanyId(), "REWARD_CLASSIFICATION", saved.getId(), Map.of("reason", "NO_APPLICABLE_TAX_POLICY", "classificationReference", classificationRef));
            return mapToClassificationDto(saved);
        }

        // Check if recipient tax profile is missing when required
        if (taxProfile == null) {
            ReferralRewardTaxClassificationEntity reqCls = ReferralRewardTaxClassificationEntity.builder()
                    .classificationReference(classificationRef)
                    .companyId(request.getCompanyId())
                    .campaignId(request.getCampaignId())
                    .referralId(request.getReferralId())
                    .applicationId(request.getApplicationId())
                    .recipientUserId(request.getRecipientUserId())
                    .rewardObligationReference(request.getRewardObligationReference())
                    .policyId(matchedPolicy.getId())
                    .policyVersionId(getLatestVersionId(matchedPolicy.getId()))
                    .policyCode(matchedPolicy.getPolicyCode())
                    .classificationStatus(TaxClassificationStatus.INFORMATION_REQUIRED)
                    .grossRewardAmount(grossReward)
                    .platformCommissionAmount(platformCommission)
                    .taxableBaseAmount(grossReward)
                    .withholdingRate(BigDecimal.ZERO)
                    .withholdingAmount(BigDecimal.ZERO)
                    .netPayableRewardAmount(grossReward.subtract(platformCommission).max(BigDecimal.ZERO))
                    .currency(currency)
                    .missingRequirements("MISSING_RECIPIENT_TAX_PROFILE")
                    .complianceNotes("Blocked: Recipient must configure tax residency and profile")
                    .classifiedAt(LocalDateTime.now())
                    .build();

            ReferralRewardTaxClassificationEntity saved = classificationRepository.save(reqCls);
            recordAuditLog(request.getCompanyId(), EventType.REWARD_TAX_COMPLIANCE_BLOCKED.name(), "REWARD_CLASSIFICATION", classificationRef, matchedPolicy.getId(), matchedPolicy.getCurrentVersion(), actorUserId, "Information required: Missing tax profile");
            publishDomainEvent(EventType.REWARD_TAX_COMPLIANCE_BLOCKED, request.getCompanyId(), "REWARD_CLASSIFICATION", saved.getId(), Map.of("reason", "MISSING_RECIPIENT_TAX_PROFILE", "classificationReference", classificationRef));
            return mapToClassificationDto(saved);
        }

        // Check documentation requirement
        if (Boolean.TRUE.equals(matchedPolicy.getRequiresTaxDocumentation()) && taxProfile.getDocumentationStatus() != TaxDocumentationStatus.VERIFIED) {
            ReferralRewardTaxClassificationEntity reqDocCls = ReferralRewardTaxClassificationEntity.builder()
                    .classificationReference(classificationRef)
                    .companyId(request.getCompanyId())
                    .campaignId(request.getCampaignId())
                    .referralId(request.getReferralId())
                    .applicationId(request.getApplicationId())
                    .recipientUserId(request.getRecipientUserId())
                    .rewardObligationReference(request.getRewardObligationReference())
                    .policyId(matchedPolicy.getId())
                    .policyVersionId(getLatestVersionId(matchedPolicy.getId()))
                    .policyCode(matchedPolicy.getPolicyCode())
                    .classificationStatus(TaxClassificationStatus.INFORMATION_REQUIRED)
                    .grossRewardAmount(grossReward)
                    .platformCommissionAmount(platformCommission)
                    .taxableBaseAmount(grossReward)
                    .withholdingRate(BigDecimal.ZERO)
                    .withholdingAmount(BigDecimal.ZERO)
                    .netPayableRewardAmount(grossReward.subtract(platformCommission).max(BigDecimal.ZERO))
                    .currency(currency)
                    .missingRequirements("REQUIRED_TAX_DOCUMENTATION_UNVERIFIED: " + matchedPolicy.getRequiredDocumentationType())
                    .complianceNotes("Blocked: Verified " + matchedPolicy.getRequiredDocumentationType() + " document required")
                    .classifiedAt(LocalDateTime.now())
                    .build();

            ReferralRewardTaxClassificationEntity saved = classificationRepository.save(reqDocCls);
            recordAuditLog(request.getCompanyId(), EventType.REWARD_TAX_COMPLIANCE_BLOCKED.name(), "REWARD_CLASSIFICATION", classificationRef, matchedPolicy.getId(), matchedPolicy.getCurrentVersion(), actorUserId, "Information required: Unverified documentation");
            publishDomainEvent(EventType.REWARD_TAX_COMPLIANCE_BLOCKED, request.getCompanyId(), "REWARD_CLASSIFICATION", saved.getId(), Map.of("reason", "TAX_DOCUMENTATION_UNVERIFIED", "classificationReference", classificationRef));
            return mapToClassificationDto(saved);
        }

        // Calculate Taxable Base
        BigDecimal taxableBase = matchedPolicy.getWithholdingBaseType() == WithholdingBaseType.NET_AFTER_PLATFORM_FEES
                ? grossReward.subtract(platformCommission).max(BigDecimal.ZERO)
                : grossReward;

        // Deterministic Calculation
        BigDecimal withholdingRate = matchedPolicy.getRatePercentage();
        BigDecimal withholdingAmount = BigDecimal.ZERO;
        TaxClassificationStatus status = TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING;

        if (matchedPolicy.getCalculationMethod() == WithholdingCalculationMethod.EXEMPT) {
            status = TaxClassificationStatus.CLASSIFIED_EXEMPT;
            withholdingAmount = BigDecimal.ZERO;
        } else if (matchedPolicy.getThresholdAmount() != null && taxableBase.compareTo(matchedPolicy.getThresholdAmount()) < 0) {
            status = TaxClassificationStatus.CLASSIFIED_EXEMPT;
            withholdingAmount = BigDecimal.ZERO;
        } else if (matchedPolicy.getCalculationMethod() == WithholdingCalculationMethod.PERCENTAGE) {
            BigDecimal rawWithholding = taxableBase.multiply(withholdingRate).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
            withholdingAmount = rawWithholding;
        } else if (matchedPolicy.getCalculationMethod() == WithholdingCalculationMethod.FIXED_AMOUNT) {
            withholdingAmount = matchedPolicy.getFlatAmount();
        }

        // Min / Max constraints
        if (status == TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING) {
            if (matchedPolicy.getMinWithholdingAmount() != null && withholdingAmount.compareTo(matchedPolicy.getMinWithholdingAmount()) < 0) {
                withholdingAmount = matchedPolicy.getMinWithholdingAmount();
            }
            if (matchedPolicy.getMaxWithholdingAmount() != null && withholdingAmount.compareTo(matchedPolicy.getMaxWithholdingAmount()) > 0) {
                withholdingAmount = matchedPolicy.getMaxWithholdingAmount();
            }
        }

        // Withholding cannot exceed taxable base
        withholdingAmount = withholdingAmount.min(taxableBase);
        withholdingAmount = currencyPrecisionService.roundToCurrencyPrecision(withholdingAmount, currency, RoundingMode.HALF_UP);

        // Net payable reward = gross - commission - withholding (min 0)
        BigDecimal netPayable = grossReward.subtract(platformCommission).subtract(withholdingAmount).max(BigDecimal.ZERO);
        netPayable = currencyPrecisionService.roundToCurrencyPrecision(netPayable, currency, RoundingMode.HALF_UP);

        ReferralRewardTaxClassificationEntity classification = ReferralRewardTaxClassificationEntity.builder()
                .classificationReference(classificationRef)
                .companyId(request.getCompanyId())
                .campaignId(request.getCampaignId())
                .referralId(request.getReferralId())
                .applicationId(request.getApplicationId())
                .recipientUserId(request.getRecipientUserId())
                .rewardObligationReference(request.getRewardObligationReference())
                .policyId(matchedPolicy.getId())
                .policyVersionId(getLatestVersionId(matchedPolicy.getId()))
                .policyCode(matchedPolicy.getPolicyCode())
                .classificationStatus(status)
                .withholdingBaseType(matchedPolicy.getWithholdingBaseType())
                .grossRewardAmount(grossReward)
                .platformCommissionAmount(platformCommission)
                .taxableBaseAmount(taxableBase)
                .withholdingRate(withholdingRate)
                .withholdingAmount(withholdingAmount)
                .netPayableRewardAmount(netPayable)
                .currency(currency)
                .missingRequirements(null)
                .complianceNotes("Classified successfully under policy " + matchedPolicy.getPolicyCode() + " v" + matchedPolicy.getCurrentVersion())
                .classifiedAt(LocalDateTime.now())
                .clearedAt(LocalDateTime.now())
                .clearedByUserId(actorUserId)
                .build();

        ReferralRewardTaxClassificationEntity saved = classificationRepository.save(classification);
        recordAuditLog(request.getCompanyId(), EventType.REWARD_TAX_CLASSIFIED.name(), "REWARD_CLASSIFICATION", classificationRef, matchedPolicy.getId(), matchedPolicy.getCurrentVersion(), actorUserId, "Reward classified: Withholding=" + withholdingAmount + " " + currency);

        publishDomainEvent(EventType.REWARD_TAX_CLASSIFIED, request.getCompanyId(), "REWARD_CLASSIFICATION", saved.getId(), Map.of(
                "classificationReference", classificationRef,
                "obligation", request.getRewardObligationReference(),
                "withholdingAmount", withholdingAmount.toPlainString(),
                "status", status.name()
        ));

        publishDomainEvent(EventType.REWARD_TAX_COMPLIANCE_CLEARED, request.getCompanyId(), "REWARD_CLASSIFICATION", saved.getId(), Map.of(
                "classificationReference", classificationRef,
                "obligation", request.getRewardObligationReference(),
                "netPayable", netPayable.toPlainString()
        ));

        return mapToClassificationDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RewardTaxClassificationDto getClassificationByReference(Long companyId, String classificationReference) {
        ReferralRewardTaxClassificationEntity entity = classificationRepository.findByClassificationReference(classificationReference)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAX_CLASSIFICATION_NOT_FOUND, "Classification not found: " + classificationReference));

        if (!entity.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Unauthorized access to company classification");
        }
        return mapToClassificationDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public RewardTaxClassificationDto getClassificationByRewardObligation(Long companyId, String rewardObligationReference) {
        ReferralRewardTaxClassificationEntity entity = classificationRepository.findByRewardObligationReference(rewardObligationReference)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAX_CLASSIFICATION_NOT_FOUND, "No classification found for reward obligation: " + rewardObligationReference));

        if (!entity.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Unauthorized access to company classification");
        }
        return mapToClassificationDto(entity);
    }

    @Override
    @Transactional
    public RewardTaxClassificationDto reviewTaxClassification(Long companyId, String classificationReference, ReviewTaxClassificationRequest request, Long actorUserId) {
        ReferralRewardTaxClassificationEntity entity = classificationRepository.findByClassificationReference(classificationReference)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAX_CLASSIFICATION_NOT_FOUND, "Classification not found: " + classificationReference));

        if (!entity.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Unauthorized access to company classification");
        }

        entity.setClassificationStatus(request.getTargetStatus());
        if (request.getOverrideWithholdingAmount() != null) {
            BigDecimal override = currencyPrecisionService.roundToCurrencyPrecision(request.getOverrideWithholdingAmount(), entity.getCurrency(), RoundingMode.HALF_UP);
            entity.setWithholdingAmount(override);
            BigDecimal net = entity.getGrossRewardAmount().subtract(entity.getPlatformCommissionAmount()).subtract(override).max(BigDecimal.ZERO);
            entity.setNetPayableRewardAmount(currencyPrecisionService.roundToCurrencyPrecision(net, entity.getCurrency(), RoundingMode.HALF_UP));
        }

        entity.setComplianceNotes("Manual review applied: " + request.getDecisionReason());
        if (request.getTargetStatus() == TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING || request.getTargetStatus() == TaxClassificationStatus.CLASSIFIED_EXEMPT) {
            entity.setClearedAt(LocalDateTime.now());
            entity.setClearedByUserId(actorUserId);
            entity.setMissingRequirements(null);
        } else {
            entity.setClearedAt(null);
            entity.setClearedByUserId(null);
        }

        ReferralRewardTaxClassificationEntity saved = classificationRepository.save(entity);
        recordAuditLog(companyId, "TAX_CLASSIFICATION_REVIEWED", "REWARD_CLASSIFICATION", classificationReference, entity.getPolicyId(), null, actorUserId, request.getDecisionReason());

        if (saved.getClearedAt() != null) {
            publishDomainEvent(EventType.REWARD_TAX_COMPLIANCE_CLEARED, companyId, "REWARD_CLASSIFICATION", saved.getId(), Map.of(
                    "classificationReference", classificationReference,
                    "status", saved.getClassificationStatus().name(),
                    "decisionReason", request.getDecisionReason()
            ));
        } else {
            publishDomainEvent(EventType.REWARD_TAX_COMPLIANCE_BLOCKED, companyId, "REWARD_CLASSIFICATION", saved.getId(), Map.of(
                    "classificationReference", classificationReference,
                    "status", saved.getClassificationStatus().name(),
                    "decisionReason", request.getDecisionReason()
            ));
        }

        return mapToClassificationDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ComplianceClearanceDto verifyComplianceClearance(Long companyId, String rewardObligationReference) {
        Optional<ReferralRewardTaxClassificationEntity> opt = classificationRepository.findByRewardObligationReference(rewardObligationReference);

        if (opt.isEmpty()) {
            return ComplianceClearanceDto.builder()
                    .cleared(false)
                    .rewardObligationReference(rewardObligationReference)
                    .classificationStatus(TaxClassificationStatus.CLASSIFICATION_PENDING)
                    .blockingReason("TAX_CLASSIFICATION_NOT_FOUND: Reward obligation has not been evaluated for tax compliance")
                    .build();
        }

        ReferralRewardTaxClassificationEntity cls = opt.get();
        if (!cls.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Tenant isolation violation");
        }

        boolean isCleared = cls.getClassificationStatus() == TaxClassificationStatus.CLASSIFIED_WITH_WITHHOLDING
                || cls.getClassificationStatus() == TaxClassificationStatus.CLASSIFIED_EXEMPT;

        return ComplianceClearanceDto.builder()
                .cleared(isCleared)
                .classificationReference(cls.getClassificationReference())
                .rewardObligationReference(cls.getRewardObligationReference())
                .classificationStatus(cls.getClassificationStatus())
                .grossRewardAmount(cls.getGrossRewardAmount())
                .withholdingAmount(cls.getWithholdingAmount())
                .netPayableRewardAmount(cls.getNetPayableRewardAmount())
                .currency(cls.getCurrency())
                .blockingReason(isCleared ? null : "REWARD_TAX_COMPLIANCE_BLOCKED: Status is " + cls.getClassificationStatus() + " (" + cls.getMissingRequirements() + ")")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RewardTaxClassificationDto> getClassifications(Long companyId, TaxClassificationStatus status, Pageable pageable) {
        if (status != null) {
            return classificationRepository.findByCompanyIdAndClassificationStatus(companyId, status, pageable).map(this::mapToClassificationDto);
        }
        return classificationRepository.findByCompanyId(companyId, pageable).map(this::mapToClassificationDto);
    }

    // ── Helper & Mapping Methods ──

    private ReferralTaxPolicyEntity getPolicyEntity(Long companyId, Long policyId) {
        ReferralTaxPolicyEntity policy = taxPolicyRepository.findById(policyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAX_POLICY_NOT_FOUND, "Tax policy not found: " + policyId));

        if (policy.getCompanyId() != null && !policy.getCompanyId().equals(companyId)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED_TAX_POLICY_OPERATION, "Unauthorized access to company tax policy");
        }
        return policy;
    }

    private void archivePolicyVersion(ReferralTaxPolicyEntity policy, String changeReason, Long actorUserId) {
        ReferralTaxPolicyVersionEntity version = ReferralTaxPolicyVersionEntity.builder()
                .policyId(policy.getId())
                .companyId(policy.getCompanyId())
                .versionNumber(policy.getCurrentVersion())
                .policyCode(policy.getPolicyCode())
                .policyName(policy.getPolicyName())
                .jurisdiction(policy.getJurisdiction())
                .recipientCategory(policy.getRecipientCategory())
                .rewardCategory(policy.getRewardCategory())
                .effectiveFrom(policy.getEffectiveFrom())
                .effectiveUntil(policy.getEffectiveUntil())
                .calculationMethod(policy.getCalculationMethod())
                .ratePercentage(policy.getRatePercentage())
                .flatAmount(policy.getFlatAmount())
                .withholdingBaseType(policy.getWithholdingBaseType())
                .thresholdAmount(policy.getThresholdAmount())
                .minWithholdingAmount(policy.getMinWithholdingAmount())
                .maxWithholdingAmount(policy.getMaxWithholdingAmount())
                .requiresTaxDocumentation(policy.getRequiresTaxDocumentation())
                .requiredDocumentationType(policy.getRequiredDocumentationType())
                .currency(policy.getCurrency())
                .changeReason(changeReason)
                .createdByUserId(actorUserId)
                .build();

        taxPolicyVersionRepository.save(version);
    }

    private Long getLatestVersionId(Long policyId) {
        return taxPolicyVersionRepository.findByPolicyIdOrderByVersionNumberDesc(policyId).stream()
                .findFirst()
                .map(ReferralTaxPolicyVersionEntity::getId)
                .orElse(null);
    }

    private void recordAuditLog(Long companyId, String eventType, String targetType, String targetRef, Long policyId, Integer policyVersion, Long actorUserId, String details) {
        try {
            ReferralTaxAuditLogEntity logEntity = ReferralTaxAuditLogEntity.builder()
                    .companyId(companyId)
                    .eventType(eventType)
                    .targetType(targetType)
                    .targetReference(targetRef)
                    .policyId(policyId)
                    .policyVersion(policyVersion)
                    .actorUserId(actorUserId)
                    .details(details)
                    .build();
            auditLogRepository.save(logEntity);
        } catch (Exception e) {
            log.error("Failed to write tax audit log", e);
        }
    }

    private void publishDomainEvent(EventType eventType, Long companyId, String entityType, Long aggregateId, Map<String, Object> payload) {
        try {
            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType(entityType != null ? entityType : "REFERRAL_TAX")
                    .aggregateId(aggregateId)
                    .tenantId(companyId != null ? String.valueOf(companyId) : null)
                    .payload(payload != null ? payload : Map.of())
                    .occurredAt(LocalDateTime.now())
                    .build();
            eventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("Failed to publish domain event {}: {}", eventType, e.getMessage());
        }
    }

    private TaxPolicyDto mapToPolicyDto(ReferralTaxPolicyEntity entity) {
        return TaxPolicyDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .policyCode(entity.getPolicyCode())
                .policyName(entity.getPolicyName())
                .description(entity.getDescription())
                .jurisdiction(entity.getJurisdiction())
                .recipientCategory(entity.getRecipientCategory())
                .rewardCategory(entity.getRewardCategory())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveUntil(entity.getEffectiveUntil())
                .status(entity.getStatus())
                .currentVersion(entity.getCurrentVersion())
                .calculationMethod(entity.getCalculationMethod())
                .ratePercentage(entity.getRatePercentage())
                .flatAmount(entity.getFlatAmount())
                .withholdingBaseType(entity.getWithholdingBaseType())
                .thresholdAmount(entity.getThresholdAmount())
                .minWithholdingAmount(entity.getMinWithholdingAmount())
                .maxWithholdingAmount(entity.getMaxWithholdingAmount())
                .requiresTaxDocumentation(entity.getRequiresTaxDocumentation())
                .requiredDocumentationType(entity.getRequiredDocumentationType())
                .currency(entity.getCurrency())
                .createdByUserId(entity.getCreatedByUserId())
                .publishedByUserId(entity.getPublishedByUserId())
                .publishedAt(entity.getPublishedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private TaxPolicyVersionDto mapToVersionDto(ReferralTaxPolicyVersionEntity entity) {
        return TaxPolicyVersionDto.builder()
                .id(entity.getId())
                .policyId(entity.getPolicyId())
                .companyId(entity.getCompanyId())
                .versionNumber(entity.getVersionNumber())
                .policyCode(entity.getPolicyCode())
                .policyName(entity.getPolicyName())
                .jurisdiction(entity.getJurisdiction())
                .recipientCategory(entity.getRecipientCategory())
                .rewardCategory(entity.getRewardCategory())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveUntil(entity.getEffectiveUntil())
                .calculationMethod(entity.getCalculationMethod())
                .ratePercentage(entity.getRatePercentage())
                .flatAmount(entity.getFlatAmount())
                .withholdingBaseType(entity.getWithholdingBaseType())
                .thresholdAmount(entity.getThresholdAmount())
                .minWithholdingAmount(entity.getMinWithholdingAmount())
                .maxWithholdingAmount(entity.getMaxWithholdingAmount())
                .requiresTaxDocumentation(entity.getRequiresTaxDocumentation())
                .requiredDocumentationType(entity.getRequiredDocumentationType())
                .currency(entity.getCurrency())
                .changeReason(entity.getChangeReason())
                .createdByUserId(entity.getCreatedByUserId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private RecipientTaxProfileDto mapToProfileDto(RecipientTaxProfileEntity entity) {
        return RecipientTaxProfileDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .companyId(entity.getCompanyId())
                .recipientCategory(entity.getRecipientCategory())
                .taxResidencyCountry(entity.getTaxResidencyCountry())
                .taxIdProvided(entity.getTaxIdProvided())
                .taxIdMasked(entity.getTaxIdMasked())
                .documentationStatus(entity.getDocumentationStatus())
                .documentationType(entity.getDocumentationType())
                .documentationReference(entity.getDocumentationReference())
                .verifiedAt(entity.getVerifiedAt())
                .verifiedByUserId(entity.getVerifiedByUserId())
                .verificationNotes(entity.getVerificationNotes())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private RewardTaxClassificationDto mapToClassificationDto(ReferralRewardTaxClassificationEntity entity) {
        return RewardTaxClassificationDto.builder()
                .id(entity.getId())
                .classificationReference(entity.getClassificationReference())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .referralId(entity.getReferralId())
                .applicationId(entity.getApplicationId())
                .recipientUserId(entity.getRecipientUserId())
                .rewardObligationReference(entity.getRewardObligationReference())
                .policyId(entity.getPolicyId())
                .policyVersionId(entity.getPolicyVersionId())
                .policyCode(entity.getPolicyCode())
                .classificationStatus(entity.getClassificationStatus())
                .withholdingBaseType(entity.getWithholdingBaseType())
                .grossRewardAmount(entity.getGrossRewardAmount())
                .platformCommissionAmount(entity.getPlatformCommissionAmount())
                .taxableBaseAmount(entity.getTaxableBaseAmount())
                .withholdingRate(entity.getWithholdingRate())
                .withholdingAmount(entity.getWithholdingAmount())
                .netPayableRewardAmount(entity.getNetPayableRewardAmount())
                .currency(entity.getCurrency())
                .missingRequirements(entity.getMissingRequirements())
                .complianceNotes(entity.getComplianceNotes())
                .classifiedAt(entity.getClassifiedAt())
                .clearedAt(entity.getClearedAt())
                .clearedByUserId(entity.getClearedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
