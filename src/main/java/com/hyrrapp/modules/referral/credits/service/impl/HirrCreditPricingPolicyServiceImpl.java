package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.model.CreditAccountOwnerRef;
import com.hyrrapp.modules.referral.credits.model.HirrCreditsQuantity;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditPricingPolicyService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditPricingPolicyServiceImpl implements HirrCreditPricingPolicyService {

    public static final String DEFAULT_VALUATION_CODE = "INTERNAL_PLATFORM_CREDIT_STANDARD";
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final BigDecimal DEFAULT_MAX_SINGLE_REDEMPTION = new BigDecimal("100000.00");

    private final HirrCreditValuationPolicyRepository valuationPolicyRepository;
    private final HirrCreditRedemptionPricingPolicyRepository pricingPolicyRepository;
    private final HirrCreditPricingDecisionRepository pricingDecisionRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final HirrCreditReservationService creditReservationService;

    // =========================================================================
    // 1. CREDIT VALUATION POLICIES (Section 3)
    // =========================================================================

    @Override
    @Transactional
    public CreditValuationPolicyDto createOrVersionValuationPolicy(
            CreateCreditValuationPolicyRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        assertPlatformAdmin(principal, "Only platform administrators (ADMIN / SUPER_ADMIN) can create or version credit valuation policies");

        if (request == null || request.getValuationCode() == null || request.getValuationCode().isBlank()) {
            throw new ReferralDomainException("ERR_VALUATION_CODE_REQUIRED", "Valuation policy code is required");
        }
        if (request.getValuationName() == null || request.getValuationName().isBlank()) {
            throw new ReferralDomainException("ERR_VALUATION_NAME_REQUIRED", "Valuation policy name is required");
        }

        String normalizedCode = request.getValuationCode().trim().toUpperCase();
        String idemKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "CRED-VAL-POL-" + normalizedCode + "-" + System.currentTimeMillis();

        Optional<HirrCreditValuationPolicyEntity> existingByIdem = valuationPolicyRepository.findByIdempotencyKey(idemKey);
        if (existingByIdem.isPresent()) {
            return toValuationPolicyDto(existingByIdem.get());
        }

        String denomination = (request.getCreditDenomination() != null && !request.getCreditDenomination().isBlank())
                ? request.getCreditDenomination().trim().toUpperCase()
                : "HIRR_CREDITS";

        // Enforce strict separation from monetary currency codes
        HirrCreditsQuantity.assertUnitIsNotCurrencyCode(denomination);

        int scale = request.getDecimalScale() != null ? request.getDecimalScale() : 2;
        if (scale < 0 || scale > 2) {
            throw new ReferralDomainException("ERR_INVALID_CREDIT_DECIMAL_SCALE",
                    "Credit valuation decimal scale must be between 0 and 2");
        }

        int ttl = request.getDefaultReservationTtlMinutes() != null ? request.getDefaultReservationTtlMinutes() : 30;
        if (ttl <= 0 || ttl > 1440) {
            throw new ReferralDomainException("ERR_INVALID_RESERVATION_TTL",
                    "Default reservation TTL must be between 1 and 1440 minutes");
        }

        BigDecimal maxRedemption = request.getMaxSingleRedemptionCredits() != null
                ? HirrCreditsQuantity.ofPositive(request.getMaxSingleRedemptionCredits()).getCredits()
                : DEFAULT_MAX_SINGLE_REDEMPTION;

        LocalDateTime effectiveFrom = request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now();
        if (request.getEffectiveTo() != null && !request.getEffectiveTo().isAfter(effectiveFrom)) {
            throw new ReferralDomainException("ERR_INVALID_POLICY_EFFECTIVE_WINDOW",
                    "Valuation policy effectiveTo must be strictly after effectiveFrom");
        }

        Optional<HirrCreditValuationPolicyEntity> latestOpt =
                valuationPolicyRepository.findFirstByValuationCodeOrderByValuationVersionDesc(normalizedCode);
        int nextVersion = latestOpt.map(v -> v.getValuationVersion() + 1).orElse(1);
        boolean activateNow = Boolean.TRUE.equals(request.getActivateImmediately());

        if (activateNow) {
            supersedeActiveValuationPolicies(normalizedCode, principal.getId());
        }

        HirrCreditValuationPolicyEntity entity = HirrCreditValuationPolicyEntity.builder()
                .valuationReference("CVP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .valuationCode(normalizedCode)
                .valuationVersion(nextVersion)
                .valuationName(request.getValuationName().trim())
                .creditDenomination(denomination)
                .decimalScale(scale)
                .monetaryEquivalenceForbidden(true)
                .cashWithdrawalForbidden(true)
                .defaultReservationTtlMinutes(ttl)
                .honorReservedQuoteOnPriceChange(request.getHonorReservedQuoteOnPriceChange() != null
                        ? request.getHonorReservedQuoteOnPriceChange() : true)
                .allowCompanyPricingOverrides(request.getAllowCompanyPricingOverrides() != null
                        ? request.getAllowCompanyPricingOverrides() : true)
                .maxSingleRedemptionCredits(maxRedemption)
                .status(activateNow ? CreditPolicyStatus.ACTIVE : CreditPolicyStatus.DRAFT)
                .effectiveFrom(effectiveFrom)
                .effectiveTo(request.getEffectiveTo())
                .description(request.getDescription())
                .idempotencyKey(idemKey)
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .publishedByUserId(activateNow ? principal.getId() : null)
                .publishedAt(activateNow ? LocalDateTime.now() : null)
                .build();

        HirrCreditValuationPolicyEntity saved = valuationPolicyRepository.save(entity);
        recordAudit("HIRR_CREDIT_VALUATION_POLICY", saved.getId(), null, principal,
                "CREATE_VALUATION_POLICY_V" + saved.getValuationVersion(), null, saved.getStatus().name(),
                "Created Hirr Credits valuation policy " + saved.getValuationCode() + " v" + saved.getValuationVersion());

        return toValuationPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditValuationPolicyDto activateValuationPolicy(
            Long valuationPolicyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        assertPlatformAdmin(principal, "Only platform administrators can activate credit valuation policies");

        HirrCreditValuationPolicyEntity policy = valuationPolicyRepository.findById(valuationPolicyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit valuation policy not found: " + valuationPolicyId));

        if (policy.getEffectiveTo() != null && !policy.getEffectiveTo().isAfter(policy.getEffectiveFrom())) {
            throw new ReferralDomainException("ERR_INVALID_POLICY_EFFECTIVE_WINDOW",
                    "Valuation policy effectiveTo must be strictly after effectiveFrom");
        }

        String previousStatus = policy.getStatus().name();
        supersedeActiveValuationPolicies(policy.getValuationCode(), principal.getId());

        policy.setStatus(CreditPolicyStatus.ACTIVE);
        policy.setPublishedByUserId(principal.getId());
        policy.setPublishedAt(LocalDateTime.now());
        policy.setUpdatedByUserId(principal.getId());
        HirrCreditValuationPolicyEntity saved = valuationPolicyRepository.save(policy);

        recordAudit("HIRR_CREDIT_VALUATION_POLICY", saved.getId(), null, principal,
                "ACTIVATE_VALUATION_POLICY", previousStatus, CreditPolicyStatus.ACTIVE.name(),
                "Activated credit valuation policy " + saved.getValuationReference());

        return toValuationPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CreditValuationPolicyDto getActiveValuationPolicy(String valuationCode) {
        String code = (valuationCode != null && !valuationCode.isBlank())
                ? valuationCode.trim().toUpperCase()
                : DEFAULT_VALUATION_CODE;

        return valuationPolicyRepository.findFirstByValuationCodeAndStatusOrderByValuationVersionDesc(code, CreditPolicyStatus.ACTIVE)
                .map(this::toValuationPolicyDto)
                .orElseGet(() -> CreditValuationPolicyDto.builder()
                        .valuationReference("CVP-DEFAULT-STANDARD")
                        .valuationCode(DEFAULT_VALUATION_CODE)
                        .valuationVersion(1)
                        .valuationName("Standard Internal Hirr Credits Valuation Policy")
                        .creditDenomination("HIRR_CREDITS")
                        .decimalScale(2)
                        .monetaryEquivalenceForbidden(true)
                        .cashWithdrawalForbidden(true)
                        .defaultReservationTtlMinutes(30)
                        .honorReservedQuoteOnPriceChange(true)
                        .allowCompanyPricingOverrides(true)
                        .maxSingleRedemptionCredits(DEFAULT_MAX_SINGLE_REDEMPTION)
                        .status(CreditPolicyStatus.ACTIVE)
                        .effectiveFrom(LocalDateTime.now().minusYears(1))
                        .build());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditValuationPolicyDto> listValuationPolicies(
            String valuationCode,
            Authentication authentication
    ) {
        requireAuthenticatedPrincipal(authentication);
        if (valuationCode != null && !valuationCode.isBlank()) {
            return valuationPolicyRepository.findByValuationCodeOrderByValuationVersionDesc(valuationCode.trim().toUpperCase())
                    .stream()
                    .map(this::toValuationPolicyDto)
                    .collect(Collectors.toList());
        }
        return valuationPolicyRepository.findByStatusOrderByValuationCodeAscValuationVersionDesc(CreditPolicyStatus.ACTIVE)
                .stream()
                .map(this::toValuationPolicyDto)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 2. PRICING POLICY LIFECYCLE & VERSIONING (Sections 4, 8, 9, 12)
    // =========================================================================

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto createDraftPricingPolicy(
            CreateCreditPricingPolicyRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        authorizePricingPolicyManagement(principal, request.getCompanyId(), request.getPlatformWideRestriction());

        String normalizedCode = request.getPolicyCode().trim().toUpperCase();
        String idemKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "CRED-PRICE-POL-" + normalizedCode + "-" + System.currentTimeMillis();

        Optional<HirrCreditRedemptionPricingPolicyEntity> existingByIdem = pricingPolicyRepository.findByIdempotencyKey(idemKey);
        if (existingByIdem.isPresent()) {
            return toPricingPolicyDto(existingByIdem.get());
        }

        // Validate scope consistency across versions of the same policyCode
        Optional<HirrCreditRedemptionPricingPolicyEntity> latestOpt =
                pricingPolicyRepository.findFirstByPolicyCodeOrderByPolicyVersionDesc(normalizedCode);
        if (latestOpt.isPresent()) {
            Long existingCompanyId = latestOpt.get().getCompanyId();
            if (!Objects.equals(existingCompanyId, request.getCompanyId())) {
                throw new ReferralDomainException("ERR_POLICY_SCOPE_MISMATCH",
                        "Policy code " + normalizedCode + " is already bound to a different tenant scope and cannot change ownership");
            }
        }

        boolean allowZeroPromo = Boolean.TRUE.equals(request.getAllowZeroCreditPromotional());
        BigDecimal normalizedCredits = validateAndNormalizeCreditPrice(request.getCreditsRequired(), allowZeroPromo);

        HirrCreditAccountType allowedAccountType = request.getAllowedAccountType() != null
                ? request.getAllowedAccountType()
                : request.getFeatureType().getDefaultAllowedAccountType();
        if (!allowedAccountType.canOwnBalance()) {
            throw new ReferralDomainException("ERR_INVALID_PRICING_ACCOUNT_TYPE",
                    "Feature redemption pricing policy must target INDIVIDUAL_CREDIT_ACCOUNT or COMPANY_CREDIT_ACCOUNT");
        }

        int minQty = request.getMinQuantity() != null ? request.getMinQuantity() : 1;
        int maxQty = request.getMaxQuantity() != null ? request.getMaxQuantity() : 100;
        if (minQty <= 0 || maxQty < minQty) {
            throw new ReferralDomainException("ERR_INVALID_QUANTITY_BOUNDS",
                    "Pricing policy minQuantity must be > 0 and maxQuantity must be >= minQuantity");
        }

        BigDecimal promoPct = request.getPromotionalDiscountPercentage() != null
                ? request.getPromotionalDiscountPercentage().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (promoPct.compareTo(BigDecimal.ZERO) < 0 || promoPct.compareTo(HUNDRED) > 0) {
            throw new ReferralDomainException("ERR_INVALID_PROMOTIONAL_DISCOUNT",
                    "Promotional discount percentage must be between 0.00 and 100.00");
        }

        BigDecimal promoCredits = request.getPromotionalDiscountCredits() != null
                ? HirrCreditsQuantity.of(request.getPromotionalDiscountCredits()).getCredits()
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        int entitlementQty = request.getEntitlementQuantity() != null ? request.getEntitlementQuantity() : 1;
        if (entitlementQty <= 0) {
            throw new ReferralDomainException("ERR_INVALID_ENTITLEMENT_QUANTITY",
                    "Entitlement quantity must be strictly positive");
        }

        int ttlMinutes = request.getReservationTtlMinutes() != null ? request.getReservationTtlMinutes() : 30;
        if (ttlMinutes <= 0 || ttlMinutes > 1440) {
            throw new ReferralDomainException("ERR_INVALID_RESERVATION_TTL",
                    "Reservation TTL must be between 1 and 1440 minutes");
        }

        LocalDateTime effectiveFrom = request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now();
        if (request.getEffectiveTo() != null && !request.getEffectiveTo().isAfter(effectiveFrom)) {
            throw new ReferralDomainException("ERR_INVALID_POLICY_EFFECTIVE_WINDOW",
                    "Pricing policy effectiveTo must be strictly after effectiveFrom");
        }

        int nextVersion = latestOpt.map(p -> p.getPolicyVersion() + 1).orElse(1);
        int defaultPrecedence = request.getCompanyId() != null ? 200 : 100;
        int precedence = request.getPriorityPrecedence() != null ? request.getPriorityPrecedence() : defaultPrecedence;

        boolean activateImmediately = Boolean.TRUE.equals(request.getActivateImmediately());
        CreditPolicyStatus initialStatus = CreditPolicyStatus.DRAFT;
        Long publishedBy = null;
        LocalDateTime publishedAt = null;

        if (activateImmediately) {
            if (effectiveFrom.isAfter(LocalDateTime.now())) {
                initialStatus = CreditPolicyStatus.SCHEDULED;
            } else {
                initialStatus = CreditPolicyStatus.ACTIVE;
                supersedePriorActiveVersions(normalizedCode, nextVersion, principal.getId());
            }
            publishedBy = principal.getId();
            publishedAt = LocalDateTime.now();
        }

        HirrCreditRedemptionPricingPolicyEntity entity = HirrCreditRedemptionPricingPolicyEntity.builder()
                .pricingReference("CPP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .policyCode(normalizedCode)
                .policyVersion(nextVersion)
                .companyId(request.getCompanyId())
                .valuationPolicyCode(request.getValuationPolicyCode() != null && !request.getValuationPolicyCode().isBlank()
                        ? request.getValuationPolicyCode().trim().toUpperCase()
                        : DEFAULT_VALUATION_CODE)
                .priorityPrecedence(precedence)
                .featureType(request.getFeatureType())
                .featureCode(request.getFeatureCode().trim().toUpperCase())
                .featureName(request.getFeatureName().trim())
                .allowedAccountType(allowedAccountType)
                .applicablePlanCode(request.getApplicablePlanCode() != null ? request.getApplicablePlanCode().trim().toUpperCase() : null)
                .creditsRequired(normalizedCredits)
                .minQuantity(minQty)
                .maxQuantity(maxQty)
                .promotionalDiscountPercentage(promoPct)
                .promotionalDiscountCredits(promoCredits)
                .allowZeroCreditPromotional(allowZeroPromo)
                .platformWideRestriction(Boolean.TRUE.equals(request.getPlatformWideRestriction()))
                .redemptionBlocked(Boolean.TRUE.equals(request.getRedemptionBlocked()))
                .allowCompanyOverride(request.getAllowCompanyOverride() != null ? request.getAllowCompanyOverride() : true)
                .entitlementQuantity(entitlementQty)
                .entitlementDurationDays(request.getEntitlementDurationDays())
                .maxRedemptionsPerPeriod(request.getMaxRedemptionsPerPeriod())
                .requiresReservation(request.getRequiresReservation() != null ? request.getRequiresReservation() : true)
                .reservationTtlMinutes(ttlMinutes)
                .honorReservedPriceVersion(request.getHonorReservedPriceVersion() != null ? request.getHonorReservedPriceVersion() : true)
                .status(initialStatus)
                .effectiveFrom(effectiveFrom)
                .effectiveTo(request.getEffectiveTo())
                .activationConditionsJson(request.getActivationConditionsJson())
                .publishedByUserId(publishedBy)
                .publishedAt(publishedAt)
                .idempotencyKey(idemKey)
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .build();

        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(entity);
        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "CREATE_PRICING_POLICY_V" + saved.getPolicyVersion(), null, saved.getStatus().name(),
                "Created credit pricing policy " + saved.getPolicyCode() + " v" + saved.getPolicyVersion());

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto updateDraftPricingPolicy(
            Long policyId,
            UpdateCreditPricingPolicyDraftRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRedemptionPricingPolicyEntity policy = pricingPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit pricing policy not found: " + policyId));

        authorizePricingPolicyManagement(principal, policy.getCompanyId(), request.getPlatformWideRestriction());

        if (policy.getStatus() != CreditPolicyStatus.DRAFT && policy.getStatus() != CreditPolicyStatus.VALIDATED) {
            throw new ReferralDomainException("ERR_POLICY_VERSION_IMMUTABLE",
                    "Published, scheduled, active, superseded, or disabled policy versions cannot be modified in place; create a new version instead");
        }

        String previousState = policy.getStatus().name() + ":credits=" + policy.getCreditsRequired();

        if (request.getFeatureName() != null && !request.getFeatureName().isBlank()) {
            policy.setFeatureName(request.getFeatureName().trim());
        }
        if (request.getApplicablePlanCode() != null) {
            policy.setApplicablePlanCode(request.getApplicablePlanCode().isBlank() ? null : request.getApplicablePlanCode().trim().toUpperCase());
        }
        if (request.getAllowZeroCreditPromotional() != null) {
            policy.setAllowZeroCreditPromotional(request.getAllowZeroCreditPromotional());
        }
        if (request.getCreditsRequired() != null) {
            policy.setCreditsRequired(validateAndNormalizeCreditPrice(
                    request.getCreditsRequired(),
                    Boolean.TRUE.equals(policy.getAllowZeroCreditPromotional())
            ));
        }
        if (request.getMinQuantity() != null) {
            policy.setMinQuantity(request.getMinQuantity());
        }
        if (request.getMaxQuantity() != null) {
            policy.setMaxQuantity(request.getMaxQuantity());
        }
        if (policy.getMinQuantity() <= 0 || policy.getMaxQuantity() < policy.getMinQuantity()) {
            throw new ReferralDomainException("ERR_INVALID_QUANTITY_BOUNDS",
                    "Pricing policy minQuantity must be > 0 and maxQuantity must be >= minQuantity");
        }
        if (request.getPromotionalDiscountPercentage() != null) {
            BigDecimal pct = request.getPromotionalDiscountPercentage().setScale(2, RoundingMode.HALF_UP);
            if (pct.compareTo(BigDecimal.ZERO) < 0 || pct.compareTo(HUNDRED) > 0) {
                throw new ReferralDomainException("ERR_INVALID_PROMOTIONAL_DISCOUNT",
                        "Promotional discount percentage must be between 0.00 and 100.00");
            }
            policy.setPromotionalDiscountPercentage(pct);
        }
        if (request.getPromotionalDiscountCredits() != null) {
            policy.setPromotionalDiscountCredits(HirrCreditsQuantity.of(request.getPromotionalDiscountCredits()).getCredits());
        }
        if (request.getPlatformWideRestriction() != null) {
            policy.setPlatformWideRestriction(request.getPlatformWideRestriction());
        }
        if (request.getRedemptionBlocked() != null) {
            policy.setRedemptionBlocked(request.getRedemptionBlocked());
        }
        if (request.getAllowCompanyOverride() != null) {
            policy.setAllowCompanyOverride(request.getAllowCompanyOverride());
        }
        if (request.getPriorityPrecedence() != null) {
            policy.setPriorityPrecedence(request.getPriorityPrecedence());
        }
        if (request.getEntitlementQuantity() != null) {
            if (request.getEntitlementQuantity() <= 0) {
                throw new ReferralDomainException("ERR_INVALID_ENTITLEMENT_QUANTITY", "Entitlement quantity must be strictly positive");
            }
            policy.setEntitlementQuantity(request.getEntitlementQuantity());
        }
        if (request.getEntitlementDurationDays() != null) {
            policy.setEntitlementDurationDays(request.getEntitlementDurationDays());
        }
        if (request.getMaxRedemptionsPerPeriod() != null) {
            policy.setMaxRedemptionsPerPeriod(request.getMaxRedemptionsPerPeriod());
        }
        if (request.getRequiresReservation() != null) {
            policy.setRequiresReservation(request.getRequiresReservation());
        }
        if (request.getReservationTtlMinutes() != null) {
            if (request.getReservationTtlMinutes() <= 0 || request.getReservationTtlMinutes() > 1440) {
                throw new ReferralDomainException("ERR_INVALID_RESERVATION_TTL", "Reservation TTL must be between 1 and 1440 minutes");
            }
            policy.setReservationTtlMinutes(request.getReservationTtlMinutes());
        }
        if (request.getHonorReservedPriceVersion() != null) {
            policy.setHonorReservedPriceVersion(request.getHonorReservedPriceVersion());
        }
        if (request.getEffectiveFrom() != null) {
            policy.setEffectiveFrom(request.getEffectiveFrom());
        }
        if (request.getEffectiveTo() != null) {
            policy.setEffectiveTo(request.getEffectiveTo());
        }
        if (policy.getEffectiveTo() != null && !policy.getEffectiveTo().isAfter(policy.getEffectiveFrom())) {
            throw new ReferralDomainException("ERR_INVALID_POLICY_EFFECTIVE_WINDOW",
                    "Pricing policy effectiveTo must be strictly after effectiveFrom");
        }
        if (request.getActivationConditionsJson() != null) {
            policy.setActivationConditionsJson(request.getActivationConditionsJson());
        }

        // Any edit to a VALIDATED draft resets it to DRAFT until re-validated
        policy.setStatus(CreditPolicyStatus.DRAFT);
        policy.setUpdatedByUserId(principal.getId());
        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(policy);

        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "UPDATE_DRAFT_PRICING_POLICY", previousState, saved.getStatus().name() + ":credits=" + saved.getCreditsRequired(),
                "Updated draft pricing policy " + saved.getPricingReference());

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditPolicyValidationResultDto validatePricingPolicy(
            Long policyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRedemptionPricingPolicyEntity policy = pricingPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit pricing policy not found: " + policyId));

        authorizePricingPolicyManagement(principal, policy.getCompanyId(), policy.getPlatformWideRestriction());

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Validate credit price and zero-credit promotional rules
        if (policy.getCreditsRequired() == null || policy.getCreditsRequired().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("ERR_NEGATIVE_CREDIT_PRICE: Credits required cannot be null or negative.");
        } else if (policy.getCreditsRequired().compareTo(BigDecimal.ZERO) == 0
                && !Boolean.TRUE.equals(policy.getAllowZeroCreditPromotional())) {
            errors.add("ERR_ZERO_CREDIT_PRICE_FORBIDDEN: Zero-credit price requires allowZeroCreditPromotional=true.");
        }

        // 2. Validate against active valuation policy cap
        CreditValuationPolicyDto valPolicy = getActiveValuationPolicy(policy.getValuationPolicyCode());
        if (policy.getCreditsRequired() != null
                && valPolicy.getMaxSingleRedemptionCredits() != null
                && policy.getCreditsRequired().compareTo(valPolicy.getMaxSingleRedemptionCredits()) > 0) {
            errors.add("ERR_EXCEEDS_VALUATION_MAX_REDEMPTION: Credits required (" + policy.getCreditsRequired()
                    + ") exceeds valuation policy maximum (" + valPolicy.getMaxSingleRedemptionCredits() + ").");
        }

        // 3. Validate effective window
        if (policy.getEffectiveFrom() == null) {
            errors.add("ERR_MISSING_EFFECTIVE_FROM: effectiveFrom is required.");
        } else if (policy.getEffectiveTo() != null && !policy.getEffectiveTo().isAfter(policy.getEffectiveFrom())) {
            errors.add("ERR_INVALID_EFFECTIVE_WINDOW: effectiveTo must be strictly after effectiveFrom.");
        }

        // 4. Validate quantity bounds
        if (policy.getMinQuantity() == null || policy.getMinQuantity() <= 0
                || policy.getMaxQuantity() == null || policy.getMaxQuantity() < policy.getMinQuantity()) {
            errors.add("ERR_INVALID_QUANTITY_BOUNDS: minQuantity must be > 0 and maxQuantity >= minQuantity.");
        }

        // 5. Check for conflicting active rules with identical precedence & overlapping effective window in the same scope
        List<HirrCreditRedemptionPricingPolicyEntity> sameScopeActive = policy.getCompanyId() != null
                ? pricingPolicyRepository.findByCompanyIdAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                        policy.getCompanyId(), policy.getFeatureType(), policy.getFeatureCode(), policy.getAllowedAccountType(), CreditPolicyStatus.ACTIVE)
                : pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                        policy.getFeatureType(), policy.getFeatureCode(), policy.getAllowedAccountType(), CreditPolicyStatus.ACTIVE);

        for (HirrCreditRedemptionPricingPolicyEntity active : sameScopeActive) {
            if (!active.getPolicyCode().equalsIgnoreCase(policy.getPolicyCode())
                    && Objects.equals(active.getPriorityPrecedence(), policy.getPriorityPrecedence())
                    && windowsOverlap(policy.getEffectiveFrom(), policy.getEffectiveTo(), active.getEffectiveFrom(), active.getEffectiveTo())) {
                errors.add("ERR_CONFLICTING_ACTIVE_POLICY_PRECEDENCE: Policy conflicts with active policy "
                        + active.getPolicyCode() + " v" + active.getPolicyVersion()
                        + " sharing identical priorityPrecedence=" + active.getPriorityPrecedence() + " and overlapping effective dates.");
            }
        }

        // 6. Check if company override is blocked by a platform-wide policy
        if (policy.getCompanyId() != null) {
            if (Boolean.FALSE.equals(valPolicy.getAllowCompanyPricingOverrides())) {
                errors.add("ERR_COMPANY_OVERRIDE_FORBIDDEN_BY_VALUATION: Active valuation policy forbids company pricing overrides.");
            }
            List<HirrCreditRedemptionPricingPolicyEntity> platformDefaults =
                    pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                            policy.getFeatureType(), policy.getFeatureCode(), policy.getAllowedAccountType(), CreditPolicyStatus.ACTIVE);
            for (HirrCreditRedemptionPricingPolicyEntity plat : platformDefaults) {
                if (Boolean.FALSE.equals(plat.getAllowCompanyOverride())) {
                    errors.add("ERR_COMPANY_OVERRIDE_FORBIDDEN_BY_PLATFORM_POLICY: Platform policy "
                            + plat.getPolicyCode() + " forbids company-specific pricing overrides for " + policy.getFeatureCode() + ".");
                }
            }
        }

        boolean valid = errors.isEmpty();
        if (valid && policy.getStatus() == CreditPolicyStatus.DRAFT) {
            policy.setStatus(CreditPolicyStatus.VALIDATED);
            policy.setUpdatedByUserId(principal.getId());
            pricingPolicyRepository.save(policy);
            recordAudit("HIRR_CREDIT_PRICING_POLICY", policy.getId(), policy.getCompanyId(), principal,
                    "VALIDATE_PRICING_POLICY", CreditPolicyStatus.DRAFT.name(), CreditPolicyStatus.VALIDATED.name(),
                    "Validated pricing policy " + policy.getPricingReference());
        }

        return CreditPolicyValidationResultDto.builder()
                .policyId(policy.getId())
                .pricingReference(policy.getPricingReference())
                .policyCode(policy.getPolicyCode())
                .policyVersion(policy.getPolicyVersion())
                .valid(valid)
                .resultingStatus(policy.getStatus())
                .errors(errors)
                .warnings(warnings)
                .build();
    }

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto publishPricingPolicy(
            Long policyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRedemptionPricingPolicyEntity policy = pricingPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit pricing policy not found: " + policyId));

        authorizePricingPolicyManagement(principal, policy.getCompanyId(), policy.getPlatformWideRestriction());

        if (policy.getStatus() == CreditPolicyStatus.SUPERSEDED
                || policy.getStatus() == CreditPolicyStatus.DISABLED
                || policy.getStatus() == CreditPolicyStatus.RETIRED) {
            throw new ReferralDomainException("ERR_CANNOT_PUBLISH_TERMINAL_POLICY",
                    "Cannot publish a policy in status " + policy.getStatus() + "; use rollback or create a new version");
        }

        CreditPolicyValidationResultDto validation = validatePricingPolicy(policyId, authentication);
        if (!validation.isValid()) {
            throw new ReferralDomainException("ERR_POLICY_VALIDATION_FAILED",
                    "Pricing policy failed validation: " + String.join("; ", validation.getErrors()));
        }

        String prevStatus = policy.getStatus().name();
        LocalDateTime now = LocalDateTime.now();

        if (policy.getEffectiveFrom() != null && policy.getEffectiveFrom().isAfter(now)) {
            policy.setStatus(CreditPolicyStatus.SCHEDULED);
        } else {
            supersedePriorActiveVersions(policy.getPolicyCode(), policy.getPolicyVersion(), principal.getId());
            policy.setStatus(CreditPolicyStatus.ACTIVE);
        }

        policy.setPublishedByUserId(principal.getId());
        policy.setPublishedAt(now);
        policy.setUpdatedByUserId(principal.getId());
        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(policy);

        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "PUBLISH_PRICING_POLICY", prevStatus, saved.getStatus().name(),
                "Published pricing policy " + saved.getPolicyCode() + " v" + saved.getPolicyVersion());

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto disablePricingPolicy(
            Long policyId,
            String reason,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditRedemptionPricingPolicyEntity policy = pricingPolicyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Credit pricing policy not found: " + policyId));

        authorizePricingPolicyManagement(principal, policy.getCompanyId(), policy.getPlatformWideRestriction());

        String prevStatus = policy.getStatus().name();
        policy.setStatus(CreditPolicyStatus.DISABLED);
        policy.setUpdatedByUserId(principal.getId());
        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(policy);

        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "DISABLE_PRICING_POLICY", prevStatus, CreditPolicyStatus.DISABLED.name(),
                reason != null && !reason.isBlank() ? reason.trim() : "Disabled pricing policy " + saved.getPricingReference());

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional
    public CreditRedemptionPricingPolicyDto rollbackPricingPolicy(
            String policyCode,
            Integer targetVersion,
            String reason,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (policyCode == null || policyCode.isBlank() || targetVersion == null) {
            throw new ReferralDomainException("ERR_INVALID_ROLLBACK_TARGET",
                    "Both policyCode and targetVersion are required for policy rollback");
        }

        String normalizedCode = policyCode.trim().toUpperCase();
        HirrCreditRedemptionPricingPolicyEntity target = pricingPolicyRepository
                .findByPolicyCodeAndPolicyVersion(normalizedCode, targetVersion)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Target pricing policy version not found: " + normalizedCode + " v" + targetVersion));

        authorizePricingPolicyManagement(principal, target.getCompanyId(), target.getPlatformWideRestriction());

        Optional<HirrCreditRedemptionPricingPolicyEntity> latestOpt =
                pricingPolicyRepository.findFirstByPolicyCodeOrderByPolicyVersionDesc(normalizedCode);
        int newVersion = latestOpt.map(p -> p.getPolicyVersion() + 1).orElse(targetVersion + 1);

        supersedePriorActiveVersions(normalizedCode, newVersion, principal.getId());

        LocalDateTime now = LocalDateTime.now();
        HirrCreditRedemptionPricingPolicyEntity rolledBack = HirrCreditRedemptionPricingPolicyEntity.builder()
                .pricingReference("CPP-RB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .policyCode(normalizedCode)
                .policyVersion(newVersion)
                .companyId(target.getCompanyId())
                .valuationPolicyCode(target.getValuationPolicyCode())
                .priorityPrecedence(target.getPriorityPrecedence())
                .featureType(target.getFeatureType())
                .featureCode(target.getFeatureCode())
                .featureName(target.getFeatureName())
                .allowedAccountType(target.getAllowedAccountType())
                .applicablePlanCode(target.getApplicablePlanCode())
                .creditsRequired(target.getCreditsRequired())
                .minQuantity(target.getMinQuantity())
                .maxQuantity(target.getMaxQuantity())
                .promotionalDiscountPercentage(target.getPromotionalDiscountPercentage())
                .promotionalDiscountCredits(target.getPromotionalDiscountCredits())
                .allowZeroCreditPromotional(target.getAllowZeroCreditPromotional())
                .platformWideRestriction(target.getPlatformWideRestriction())
                .redemptionBlocked(target.getRedemptionBlocked())
                .allowCompanyOverride(target.getAllowCompanyOverride())
                .entitlementQuantity(target.getEntitlementQuantity())
                .entitlementDurationDays(target.getEntitlementDurationDays())
                .maxRedemptionsPerPeriod(target.getMaxRedemptionsPerPeriod())
                .requiresReservation(target.getRequiresReservation())
                .reservationTtlMinutes(target.getReservationTtlMinutes())
                .honorReservedPriceVersion(target.getHonorReservedPriceVersion())
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(now)
                .effectiveTo(null)
                .activationConditionsJson(target.getActivationConditionsJson())
                .rollbackFromVersion(targetVersion)
                .publishedByUserId(principal.getId())
                .publishedAt(now)
                .idempotencyKey("CRED-PRICE-RB-" + normalizedCode + "-V" + newVersion + "-" + UUID.randomUUID().toString().substring(0, 6))
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .build();

        HirrCreditRedemptionPricingPolicyEntity saved = pricingPolicyRepository.save(rolledBack);
        recordAudit("HIRR_CREDIT_PRICING_POLICY", saved.getId(), saved.getCompanyId(), principal,
                "ROLLBACK_PRICING_POLICY_TO_V" + targetVersion, "V" + (newVersion - 1), "V" + newVersion + ":ACTIVE",
                reason != null && !reason.isBlank()
                        ? reason.trim()
                        : "Rolled back policy " + normalizedCode + " to snapshot of v" + targetVersion + " as new v" + newVersion);

        return toPricingPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditRedemptionPricingPolicyDto> listPricingPolicies(
            Long companyId,
            RedeemableFeatureType featureType,
            CreditPolicyStatus status,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (companyId != null) {
            assertCanViewCompanyPricingPolicy(principal, companyId);
        }

        List<HirrCreditRedemptionPricingPolicyEntity> baseList;
        if (companyId != null) {
            baseList = pricingPolicyRepository.findByCompanyIdOrderByFeatureCodeAscPolicyVersionDesc(companyId);
        } else if (status != null) {
            baseList = pricingPolicyRepository.findByStatusOrderByFeatureCodeAscPolicyVersionDesc(status);
        } else {
            baseList = pricingPolicyRepository.findByCompanyIdIsNullOrderByFeatureCodeAscPolicyVersionDesc();
        }

        return baseList.stream()
                .filter(p -> companyId == null ? p.getCompanyId() == null : Objects.equals(p.getCompanyId(), companyId))
                .filter(p -> featureType == null || p.getFeatureType() == featureType)
                .filter(p -> status == null || p.getStatus() == status)
                .map(this::toPricingPolicyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditRedemptionPricingPolicyDto> getPolicyVersionHistory(
            String policyCode,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (policyCode == null || policyCode.isBlank()) {
            throw new ReferralDomainException("ERR_POLICY_CODE_REQUIRED", "Policy code is required");
        }
        List<HirrCreditRedemptionPricingPolicyEntity> versions =
                pricingPolicyRepository.findByPolicyCodeOrderByPolicyVersionDesc(policyCode.trim().toUpperCase());
        if (!versions.isEmpty() && versions.getFirst().getCompanyId() != null) {
            assertCanViewCompanyPricingPolicy(principal, versions.getFirst().getCompanyId());
        }
        return versions.stream()
                .map(this::toPricingPolicyDto)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 3. AUTHORITATIVE PRICE CALCULATION, PRECEDENCE & ELIGIBILITY (Sections 5–7)
    // =========================================================================

    @Override
    @Transactional
    public CreditPricingDecisionDto calculateRedemptionPrice(
            CalculateCreditPriceRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getAccountType() == null || request.getFeatureType() == null
                || request.getFeatureCode() == null || request.getFeatureCode().isBlank()) {
            throw new ReferralDomainException("ERR_INVALID_PRICING_REQUEST",
                    "accountType, featureType, and featureCode are required for credit price calculation");
        }

        // 1. Validate caller ownership & tenant isolation
        CreditAccountOwnerRef ownerRef = CreditAccountOwnerRef.of(
                request.getAccountType(), request.getOwnerUserId(), request.getCompanyId()
        );
        if (ownerRef.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(ownerRef.getOwnerUserId()) && !isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Access denied: Cannot evaluate or quote credit pricing for another user's individual account");
            }
        } else if (ownerRef.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            assertCanViewCompanyPricingPolicy(principal, ownerRef.getCompanyId());
        }

        // 2. Idempotency check if idempotencyKey provided
        String idemKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "CPDEC-" + UUID.randomUUID().toString();
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<HirrCreditPricingDecisionEntity> existingDec = pricingDecisionRepository.findByIdempotencyKey(idemKey);
            if (existingDec.isPresent()) {
                return toPricingDecisionDto(existingDec.get());
            }
        }

        int quantity = request.getQuantity() != null ? request.getQuantity() : 1;
        if (quantity <= 0) {
            throw new ReferralDomainException("ERR_INVALID_REDEMPTION_QUANTITY",
                    "Requested redemption quantity must be strictly positive");
        }

        LocalDateTime evalTime = request.getEvaluationTimestamp() != null ? request.getEvaluationTimestamp() : LocalDateTime.now();
        String normalizedFeatureCode = request.getFeatureCode().trim().toUpperCase();
        List<String> rejectionReasons = new ArrayList<>();

        // 3. Check platform-wide restriction first (Company overrides CANNOT bypass platform-wide restrictions)
        List<HirrCreditRedemptionPricingPolicyEntity> platformRestrictions =
                pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndPlatformWideRestrictionTrueAndRedemptionBlockedTrue(
                        request.getFeatureType(), normalizedFeatureCode);
        Optional<HirrCreditRedemptionPricingPolicyEntity> activeRestriction = platformRestrictions.stream()
                .filter(p -> p.getStatus() == CreditPolicyStatus.ACTIVE && isEffectiveAt(p, evalTime))
                .findFirst();

        if (activeRestriction.isPresent()) {
            HirrCreditRedemptionPricingPolicyEntity blockPol = activeRestriction.get();
            rejectionReasons.add("ERR_PLATFORM_RESTRICTION_BLOCKED: Feature " + normalizedFeatureCode
                    + " is blocked by platform-wide restriction policy " + blockPol.getPolicyCode() + " v" + blockPol.getPolicyVersion());
            return persistAndReturnDecision(
                    request, blockPol, PricingPolicyScope.PLATFORM_RESTRICTION_BLOCK, quantity,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    false, "PLATFORM_RESTRICTION_BLOCKED", rejectionReasons, evalTime, idemKey, principal.getId()
            );
        }

        // 4. Resolve Platform Default & Company Override Precedence (Section 6)
        List<HirrCreditRedemptionPricingPolicyEntity> platformCandidates =
                pricingPolicyRepository.findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                        request.getFeatureType(), normalizedFeatureCode, request.getAccountType(), CreditPolicyStatus.ACTIVE);
        Optional<HirrCreditRedemptionPricingPolicyEntity> platformActiveOpt = platformCandidates.stream()
                .filter(p -> isEffectiveAt(p, evalTime))
                .findFirst();

        boolean companyOverrideAllowedByPlatform = platformActiveOpt
                .map(p -> !Boolean.FALSE.equals(p.getAllowCompanyOverride()))
                .orElse(true);

        HirrCreditRedemptionPricingPolicyEntity resolvedPolicy = null;
        PricingPolicyScope resolvedScope = PricingPolicyScope.PLATFORM_DEFAULT;

        if (request.getCompanyId() != null && companyOverrideAllowedByPlatform) {
            List<HirrCreditRedemptionPricingPolicyEntity> companyCandidates =
                    pricingPolicyRepository.findByCompanyIdAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
                            request.getCompanyId(), request.getFeatureType(), normalizedFeatureCode, request.getAccountType(), CreditPolicyStatus.ACTIVE);
            Optional<HirrCreditRedemptionPricingPolicyEntity> companyActiveOpt = companyCandidates.stream()
                    .filter(p -> isEffectiveAt(p, evalTime))
                    .findFirst();
            if (companyActiveOpt.isPresent()) {
                CreditValuationPolicyDto valCheck = getActiveValuationPolicy(companyActiveOpt.get().getValuationPolicyCode());
                if (!Boolean.FALSE.equals(valCheck.getAllowCompanyPricingOverrides())) {
                    resolvedPolicy = companyActiveOpt.get();
                    resolvedScope = PricingPolicyScope.COMPANY_OVERRIDE;
                }
            }
        }

        if (resolvedPolicy == null && platformActiveOpt.isPresent()) {
            resolvedPolicy = platformActiveOpt.get();
            resolvedScope = PricingPolicyScope.PLATFORM_DEFAULT;
        }

        // Also check if a policy exists for the feature under a different allowedAccountType so we can report INCOMPATIBLE_ACCOUNT_TYPE clearly
        if (resolvedPolicy == null) {
            Optional<HirrCreditRedemptionPricingPolicyEntity> otherAccountPolicy = pricingPolicyRepository
                    .findByStatusOrderByFeatureCodeAscPolicyVersionDesc(CreditPolicyStatus.ACTIVE)
                    .stream()
                    .filter(p -> p.getFeatureType() == request.getFeatureType()
                            && p.getFeatureCode().equalsIgnoreCase(normalizedFeatureCode)
                            && (p.getCompanyId() == null || Objects.equals(p.getCompanyId(), request.getCompanyId()))
                            && isEffectiveAt(p, evalTime))
                    .findFirst();

            if (otherAccountPolicy.isPresent()) {
                HirrCreditRedemptionPricingPolicyEntity mismatchPol = otherAccountPolicy.get();
                rejectionReasons.add("ERR_ACCOUNT_TYPE_NOT_ELIGIBLE_FOR_FEATURE: " + request.getAccountType()
                        + " cannot redeem feature " + normalizedFeatureCode + " requiring " + mismatchPol.getAllowedAccountType());
                return persistAndReturnDecision(
                        request, mismatchPol,
                        mismatchPol.getCompanyId() != null ? PricingPolicyScope.COMPANY_OVERRIDE : PricingPolicyScope.PLATFORM_DEFAULT,
                        quantity,
                        mismatchPol.getCreditsRequired(),
                        mismatchPol.getCreditsRequired().multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP),
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        mismatchPol.getCreditsRequired().multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP),
                        false, "INCOMPATIBLE_ACCOUNT_TYPE", rejectionReasons, evalTime, idemKey, principal.getId()
                );
            }

            rejectionReasons.add("ERR_NO_ACTIVE_PRICING_POLICY: No active and currently effective credit pricing policy found for feature "
                    + normalizedFeatureCode + " (" + request.getFeatureType() + ").");
            return persistAndReturnDecision(
                    request, null, PricingPolicyScope.PLATFORM_DEFAULT, quantity,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    false, "NO_ACTIVE_PRICING_POLICY", rejectionReasons, evalTime, idemKey, principal.getId()
            );
        }

        // 5. Exact BigDecimal Pricing Calculation (Section 5)
        CreditValuationPolicyDto valuationPolicy = getActiveValuationPolicy(resolvedPolicy.getValuationPolicyCode());
        BigDecimal unitPrice = resolvedPolicy.getCreditsRequired().setScale(2, RoundingMode.HALF_UP);
        BigDecimal grossAmount = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);

        BigDecimal pctDiscount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (resolvedPolicy.getPromotionalDiscountPercentage() != null
                && resolvedPolicy.getPromotionalDiscountPercentage().compareTo(BigDecimal.ZERO) > 0) {
            pctDiscount = grossAmount.multiply(resolvedPolicy.getPromotionalDiscountPercentage())
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        }
        BigDecimal fixedDiscount = resolvedPolicy.getPromotionalDiscountCredits() != null
                ? resolvedPolicy.getPromotionalDiscountCredits().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalDiscount = pctDiscount.add(fixedDiscount).min(grossAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal netTotalRequired = grossAmount.subtract(totalDiscount).setScale(2, RoundingMode.HALF_UP);

        // 6. Redemption Policy Eligibility Evaluation (Section 7)
        String primaryDecisionCode = "ELIGIBLE_PRICING_APPROVED";

        if (Boolean.TRUE.equals(resolvedPolicy.getRedemptionBlocked())) {
            rejectionReasons.add("ERR_REDEMPTION_BLOCKED_BY_POLICY: Feature redemption is blocked by policy " + resolvedPolicy.getPolicyCode());
            primaryDecisionCode = "REDEMPTION_BLOCKED_BY_POLICY";
        }

        if (!request.getAccountType().canRedeemTarget(resolvedPolicy.getAllowedAccountType())) {
            rejectionReasons.add("ERR_ACCOUNT_TYPE_NOT_ELIGIBLE_FOR_FEATURE: " + request.getAccountType()
                    + " cannot redeem feature requiring " + resolvedPolicy.getAllowedAccountType());
            if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                primaryDecisionCode = "INCOMPATIBLE_ACCOUNT_TYPE";
            }
        }

        if (quantity < resolvedPolicy.getMinQuantity() || quantity > resolvedPolicy.getMaxQuantity()) {
            rejectionReasons.add("ERR_QUANTITY_OUT_OF_BOUNDS: Requested quantity (" + quantity
                    + ") is outside policy bounds [" + resolvedPolicy.getMinQuantity() + ".." + resolvedPolicy.getMaxQuantity() + "].");
            if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                primaryDecisionCode = "QUANTITY_OUT_OF_BOUNDS";
            }
        }

        if (netTotalRequired.compareTo(BigDecimal.ZERO) == 0 && !Boolean.TRUE.equals(resolvedPolicy.getAllowZeroCreditPromotional())) {
            rejectionReasons.add("ERR_ZERO_NET_CREDIT_PRICE_FORBIDDEN: Net credit requirement is 0.00 without allowZeroCreditPromotional=true.");
            if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                primaryDecisionCode = "ZERO_CREDIT_PRICE_FORBIDDEN";
            }
        }

        if (valuationPolicy.getMaxSingleRedemptionCredits() != null
                && netTotalRequired.compareTo(valuationPolicy.getMaxSingleRedemptionCredits()) > 0) {
            rejectionReasons.add("ERR_EXCEEDS_VALUATION_MAX_REDEMPTION: Net credit requirement (" + netTotalRequired
                    + ") exceeds valuation policy maximum single redemption cap (" + valuationPolicy.getMaxSingleRedemptionCredits() + ").");
            if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                primaryDecisionCode = "EXCEEDS_VALUATION_MAX_CAP";
            }
        }

        // Check required subscription plan compatibility if applicablePlanCode is specified on policy and caller supplied currentSubscriptionPlanCode
        if (resolvedPolicy.getApplicablePlanCode() != null && !resolvedPolicy.getApplicablePlanCode().isBlank()
                && request.getCurrentSubscriptionPlanCode() != null) {
            if (!resolvedPolicy.getApplicablePlanCode().equalsIgnoreCase(request.getCurrentSubscriptionPlanCode().trim())) {
                rejectionReasons.add("ERR_INCOMPATIBLE_SUBSCRIPTION_PLAN: Feature requires plan "
                        + resolvedPolicy.getApplicablePlanCode() + " but caller has " + request.getCurrentSubscriptionPlanCode());
                if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                    primaryDecisionCode = "INCOMPATIBLE_SUBSCRIPTION_PLAN";
                }
            }
        }

        // Check period redemption limit if configured
        if (resolvedPolicy.getMaxRedemptionsPerPeriod() != null && request.getPeriodRedemptionCountSoFar() != null) {
            if (request.getPeriodRedemptionCountSoFar() + quantity > resolvedPolicy.getMaxRedemptionsPerPeriod()) {
                rejectionReasons.add("ERR_REDEMPTION_PERIOD_LIMIT_EXCEEDED: Redemption would exceed maxRedemptionsPerPeriod ("
                        + resolvedPolicy.getMaxRedemptionsPerPeriod() + ").");
                if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                    primaryDecisionCode = "REDEMPTION_LIMIT_EXCEEDED";
                }
            }
        }

        // Check target feature eligibility
        if (Boolean.FALSE.equals(request.getTargetFeatureEligible())) {
            rejectionReasons.add("ERR_FEATURE_ENTITLEMENT_INELIGIBLE: Target feature service reported ineligibility.");
            if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                primaryDecisionCode = "FEATURE_ENTITLEMENT_INELIGIBLE";
            }
        }

        // Check wallet status & available credit balance if wallet exists or availableCreditsOverride provided
        Optional<HirrCreditAccountPositionEntity> walletOpt = resolveWalletForOwner(ownerRef);
        if (walletOpt.isPresent()) {
            HirrCreditAccountPositionEntity wallet = walletOpt.get();
            if (Boolean.TRUE.equals(wallet.getFrozenForFraud()) || wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
                rejectionReasons.add("ERR_WALLET_NOT_ACTIVE_OR_FROZEN: Wallet " + wallet.getAccountReference()
                        + " is in status " + wallet.getWalletStatus() + " (frozenForFraud=" + wallet.getFrozenForFraud() + ").");
                if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                    primaryDecisionCode = "WALLET_FROZEN_OR_INACTIVE";
                }
            }
            BigDecimal availableToCheck = request.getAvailableCreditsOverride() != null
                    ? request.getAvailableCreditsOverride().setScale(2, RoundingMode.HALF_UP)
                    : wallet.getAvailableCredits();
            if (availableToCheck.compareTo(netTotalRequired) < 0) {
                rejectionReasons.add("ERR_INSUFFICIENT_AVAILABLE_CREDITS: Available credits (" + availableToCheck
                        + ") are less than required credits (" + netTotalRequired + ").");
                if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                    primaryDecisionCode = "INSUFFICIENT_AVAILABLE_CREDITS";
                }
            }
        } else if (request.getAvailableCreditsOverride() != null) {
            BigDecimal availableToCheck = request.getAvailableCreditsOverride().setScale(2, RoundingMode.HALF_UP);
            if (availableToCheck.compareTo(netTotalRequired) < 0) {
                rejectionReasons.add("ERR_INSUFFICIENT_AVAILABLE_CREDITS: Available credits (" + availableToCheck
                        + ") are less than required credits (" + netTotalRequired + ").");
                if ("ELIGIBLE_PRICING_APPROVED".equals(primaryDecisionCode)) {
                    primaryDecisionCode = "INSUFFICIENT_AVAILABLE_CREDITS";
                }
            }
        }

        boolean eligible = rejectionReasons.isEmpty();
        return persistAndReturnDecision(
                request, resolvedPolicy, resolvedScope, quantity,
                unitPrice, grossAmount, totalDiscount, netTotalRequired,
                eligible, primaryDecisionCode, rejectionReasons, evalTime, idemKey, principal.getId()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public CreditPricingDecisionDto getPricingDecisionByReference(
            String decisionReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditPricingDecisionEntity decision = pricingDecisionRepository.findByDecisionReference(decisionReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit pricing decision not found: " + decisionReference));

        if (decision.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(decision.getOwnerUserId()) && !isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Access denied to pricing decision " + decisionReference);
            }
        } else if (decision.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            assertCanViewCompanyPricingPolicy(principal, decision.getCompanyId());
        }

        return toPricingDecisionDto(decision);
    }

    // =========================================================================
    // 4. MODULE 64 RESERVATION INTEGRATION (Section 10)
    // =========================================================================

    @Override
    @Transactional
    public CreditReservationDto reserveCreditsForPricingDecision(
            ReserveCreditsFromPricingDecisionRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getDecisionReference() == null || request.getDecisionReference().isBlank()) {
            throw new ReferralDomainException("ERR_DECISION_REFERENCE_REQUIRED",
                    "decisionReference is required to reserve credits from a pricing decision");
        }

        HirrCreditPricingDecisionEntity decision = pricingDecisionRepository
                .findWithLockByDecisionReference(request.getDecisionReference().trim())
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Credit pricing decision not found: " + request.getDecisionReference()));

        // Verify caller ownership matches the pricing decision owner
        if (decision.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT) {
            if (!principal.getId().equals(decision.getOwnerUserId()) && !isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Access denied: Cannot reserve credits using another user's pricing decision");
            }
        } else if (decision.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT) {
            authorizeCompanyRedemptionReservation(principal, decision.getCompanyId());
        }

        // Idempotent replay if already bound to a reservation
        if (decision.getQuoteStatus() == PricingDecisionQuoteStatus.BOUND_TO_RESERVATION
                && decision.getBoundReservationReference() != null) {
            return creditReservationService.getReservationByReference(decision.getBoundReservationReference(), authentication);
        }

        // Reject ineligible or rejected pricing decisions
        if (!Boolean.TRUE.equals(decision.getEligible()) || decision.getQuoteStatus() == PricingDecisionQuoteStatus.REJECTED) {
            throw new ReferralDomainException("ERR_PRICING_DECISION_INELIGIBLE",
                    "Cannot reserve credits for an ineligible pricing decision (" + decision.getEligibilityDecisionCode() + ")");
        }

        // Check quote expiration
        LocalDateTime now = LocalDateTime.now();
        if (decision.getExpiresAt() != null && now.isAfter(decision.getExpiresAt())) {
            decision.setQuoteStatus(PricingDecisionQuoteStatus.EXPIRED);
            pricingDecisionRepository.save(decision);
            throw new ReferralDomainException("ERR_PRICING_QUOTE_EXPIRED",
                    "Pricing decision quote " + decision.getDecisionReference() + " expired at " + decision.getExpiresAt());
        }

        // Guard against client-supplied price tampering
        if (request.getClientAssertedCreditAmount() != null) {
            BigDecimal clientAmount = request.getClientAssertedCreditAmount().setScale(2, RoundingMode.HALF_UP);
            if (clientAmount.compareTo(decision.getTotalCreditRequirement()) != 0) {
                throw new ReferralDomainException("ERR_CLIENT_PRICE_TAMPERING_DETECTED",
                        "Client-supplied credit amount (" + clientAmount + ") does not match authoritative pricing decision amount ("
                                + decision.getTotalCreditRequirement() + ")");
            }
        }

        // Verify policy version state (honorReservedPriceVersion semantics)
        int ttlMinutes = 30;
        if (decision.getPolicyId() != null) {
            HirrCreditRedemptionPricingPolicyEntity policy = pricingPolicyRepository.findById(decision.getPolicyId())
                    .orElseThrow(() -> new ReferralNotFoundException("Underlying pricing policy not found for decision"));
            ttlMinutes = policy.getReservationTtlMinutes() != null ? policy.getReservationTtlMinutes() : 30;

            if (policy.getStatus() == CreditPolicyStatus.DISABLED || Boolean.TRUE.equals(policy.getRedemptionBlocked())) {
                throw new ReferralDomainException("ERR_PRICING_POLICY_DISABLED",
                        "Underlying pricing policy " + policy.getPolicyCode() + " v" + policy.getPolicyVersion() + " has been disabled");
            }
            if (policy.getStatus() == CreditPolicyStatus.SUPERSEDED
                    && !Boolean.TRUE.equals(policy.getHonorReservedPriceVersion())) {
                throw new ReferralDomainException("ERR_STALE_POLICY_VERSION_NOT_HONORED",
                        "Policy " + policy.getPolicyCode() + " v" + policy.getPolicyVersion()
                                + " was superseded and does not allow honoring prior quoted versions; please request a new quote");
            }
        }

        // Resolve wallet if walletReference / accountPositionId not explicitly passed
        Long accountPositionId = request.getAccountPositionId();
        String walletReference = request.getWalletReference();
        if (accountPositionId == null && (walletReference == null || walletReference.isBlank())) {
            CreditAccountOwnerRef ownerRef = CreditAccountOwnerRef.of(
                    decision.getAccountType(), decision.getOwnerUserId(), decision.getCompanyId()
            );
            HirrCreditAccountPositionEntity wallet = resolveWalletForOwner(ownerRef)
                    .orElseThrow(() -> new ReferralNotFoundException("Active credit wallet not found for pricing decision owner"));
            accountPositionId = wallet.getId();
            walletReference = wallet.getAccountReference();
        }

        CreateCreditReservationRequest resReq = CreateCreditReservationRequest.builder()
                .accountPositionId(accountPositionId)
                .walletReference(walletReference)
                .amount(decision.getTotalCreditRequirement())
                .featureType(decision.getFeatureType())
                .businessOperationType(request.getBusinessOperationType().trim())
                .businessOperationReference(request.getBusinessOperationReference())
                .reservationNotes(request.getReservationNotes() != null
                        ? request.getReservationNotes()
                        : "Bound to pricing decision " + decision.getDecisionReference() + " (" + decision.getPolicyCode() + " v" + decision.getPolicyVersion() + ")")
                .ttlMinutes(ttlMinutes)
                .pricingDecisionReference(decision.getDecisionReference())
                .pricingPolicyCode(decision.getPolicyCode())
                .pricingPolicyVersion(decision.getPolicyVersion())
                .idempotencyKey(request.getIdempotencyKey().trim())
                .correlationId(request.getCorrelationId() != null ? request.getCorrelationId() : decision.getCorrelationId())
                .build();

        CreditReservationDto reservation = creditReservationService.createReservation(resReq, authentication);

        decision.setQuoteStatus(PricingDecisionQuoteStatus.BOUND_TO_RESERVATION);
        decision.setBoundReservationReference(reservation.getReservationReference());
        pricingDecisionRepository.save(decision);

        recordAudit("HIRR_CREDIT_PRICING_DECISION", decision.getId(), decision.getCompanyId(), principal,
                "BIND_DECISION_TO_RESERVATION", PricingDecisionQuoteStatus.QUOTED.name(),
                PricingDecisionQuoteStatus.BOUND_TO_RESERVATION.name() + ":" + reservation.getReservationReference(),
                "Bound pricing decision " + decision.getDecisionReference() + " to reservation " + reservation.getReservationReference());

        return reservation;
    }

    // =========================================================================
    // PRIVATE HELPERS
    // =========================================================================

    private BigDecimal validateAndNormalizeCreditPrice(BigDecimal rawCredits, boolean allowZeroPromotional) {
        if (rawCredits == null) {
            throw new ReferralDomainException("ERR_CREDIT_PRICE_REQUIRED", "Credits required cannot be null");
        }
        if (rawCredits.scale() > 2) {
            throw new ReferralDomainException("ERR_INVALID_CREDIT_PRECISION",
                    "Credit price cannot exceed 2 decimal places: " + rawCredits);
        }
        BigDecimal normalized = rawCredits.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralDomainException("ERR_NEGATIVE_CREDIT_PRICE",
                    "Credit price cannot be negative: " + normalized);
        }
        if (normalized.compareTo(BigDecimal.ZERO) == 0 && !allowZeroPromotional) {
            throw new ReferralDomainException("ERR_ZERO_CREDIT_PRICE_FORBIDDEN",
                    "Zero-credit price is forbidden unless allowZeroCreditPromotional=true is explicitly enabled");
        }
        return normalized;
    }

    private void supersedeActiveValuationPolicies(String valuationCode, Long actorUserId) {
        List<HirrCreditValuationPolicyEntity> existing =
                valuationPolicyRepository.findByValuationCodeOrderByValuationVersionDesc(valuationCode);
        for (HirrCreditValuationPolicyEntity pol : existing) {
            if (pol.getStatus() == CreditPolicyStatus.ACTIVE) {
                pol.setStatus(CreditPolicyStatus.SUPERSEDED);
                pol.setUpdatedByUserId(actorUserId);
                valuationPolicyRepository.save(pol);
            }
        }
    }

    private void supersedePriorActiveVersions(String policyCode, Integer newVersion, Long actorUserId) {
        List<HirrCreditRedemptionPricingPolicyEntity> allVersions =
                pricingPolicyRepository.findByPolicyCodeOrderByPolicyVersionDesc(policyCode);
        for (HirrCreditRedemptionPricingPolicyEntity ver : allVersions) {
            if (!Objects.equals(ver.getPolicyVersion(), newVersion)
                    && (ver.getStatus() == CreditPolicyStatus.ACTIVE
                    || ver.getStatus() == CreditPolicyStatus.PUBLISHED
                    || ver.getStatus() == CreditPolicyStatus.SCHEDULED)) {
                ver.setStatus(CreditPolicyStatus.SUPERSEDED);
                ver.setSupersededByVersion(newVersion);
                ver.setUpdatedByUserId(actorUserId);
                pricingPolicyRepository.save(ver);
            }
        }
    }

    private boolean isEffectiveAt(HirrCreditRedemptionPricingPolicyEntity policy, LocalDateTime evalTime) {
        if (policy.getEffectiveFrom() != null && evalTime.isBefore(policy.getEffectiveFrom())) {
            return false;
        }
        if (policy.getEffectiveTo() != null && evalTime.isAfter(policy.getEffectiveTo())) {
            return false;
        }
        return true;
    }

    private boolean windowsOverlap(
            LocalDateTime startA, LocalDateTime endA,
            LocalDateTime startB, LocalDateTime endB
    ) {
        LocalDateTime effectiveStartA = startA != null ? startA : LocalDateTime.MIN;
        LocalDateTime effectiveEndA = endA != null ? endA : LocalDateTime.MAX;
        LocalDateTime effectiveStartB = startB != null ? startB : LocalDateTime.MIN;
        LocalDateTime effectiveEndB = endB != null ? endB : LocalDateTime.MAX;
        return !effectiveStartA.isAfter(effectiveEndB) && !effectiveStartB.isAfter(effectiveEndA);
    }

    private Optional<HirrCreditAccountPositionEntity> resolveWalletForOwner(CreditAccountOwnerRef ownerRef) {
        if (ownerRef.getAccountType() == HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT && ownerRef.getOwnerUserId() != null) {
            return accountPositionRepository.findByAccountTypeAndOwnerUserId(
                    HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, ownerRef.getOwnerUserId());
        }
        if (ownerRef.getAccountType() == HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT && ownerRef.getCompanyId() != null) {
            return accountPositionRepository.findByAccountTypeAndCompanyId(
                    HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, ownerRef.getCompanyId());
        }
        return Optional.empty();
    }

    private CreditPricingDecisionDto persistAndReturnDecision(
            CalculateCreditPriceRequest request,
            HirrCreditRedemptionPricingPolicyEntity policy,
            PricingPolicyScope scopeResolved,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            BigDecimal netTotalRequired,
            boolean eligible,
            String decisionCode,
            List<String> rejectionReasons,
            LocalDateTime evalTime,
            String idemKey,
            Long actorUserId
    ) {
        CreditValuationPolicyDto valPol = getActiveValuationPolicy(
                policy != null ? policy.getValuationPolicyCode() : DEFAULT_VALUATION_CODE);
        int ttlMinutes = policy != null && policy.getReservationTtlMinutes() != null
                ? policy.getReservationTtlMinutes()
                : (valPol.getDefaultReservationTtlMinutes() != null ? valPol.getDefaultReservationTtlMinutes() : 30);

        int entitlementGranted = (eligible && policy != null && policy.getEntitlementQuantity() != null)
                ? policy.getEntitlementQuantity() * quantity
                : 0;

        HirrCreditPricingDecisionEntity entity = HirrCreditPricingDecisionEntity.builder()
                .decisionReference("CPDEC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                .policyId(policy != null ? policy.getId() : null)
                .policyReference(policy != null ? policy.getPricingReference() : null)
                .policyCode(policy != null ? policy.getPolicyCode() : null)
                .policyVersion(policy != null ? policy.getPolicyVersion() : null)
                .valuationPolicyCode(valPol.getValuationCode())
                .valuationPolicyVersion(valPol.getValuationVersion())
                .scopeResolved(scopeResolved)
                .companyId(request.getCompanyId())
                .ownerUserId(request.getOwnerUserId())
                .accountType(request.getAccountType())
                .featureType(request.getFeatureType())
                .featureCode(request.getFeatureCode().trim().toUpperCase())
                .applicablePlanCode(policy != null ? policy.getApplicablePlanCode() : request.getCurrentSubscriptionPlanCode())
                .quantity(quantity)
                .unitCreditPrice(unitPrice)
                .grossCreditAmount(grossAmount)
                .discountCreditAmount(discountAmount)
                .totalCreditRequirement(netTotalRequired)
                .entitlementQuantityGranted(entitlementGranted)
                .entitlementDurationDays(policy != null ? policy.getEntitlementDurationDays() : null)
                .eligible(eligible)
                .eligibilityDecisionCode(decisionCode)
                .rejectionReasonsJson(rejectionReasons.isEmpty() ? null : String.join(" | ", rejectionReasons))
                .quoteStatus(eligible ? PricingDecisionQuoteStatus.QUOTED : PricingDecisionQuoteStatus.REJECTED)
                .expiresAt(eligible ? evalTime.plusMinutes(ttlMinutes) : null)
                .idempotencyKey(idemKey)
                .correlationId(request.getCorrelationId())
                .evaluatedByUserId(actorUserId)
                .evaluatedAt(evalTime)
                .build();

        if (!Boolean.FALSE.equals(request.getPersistDecisionQuote())) {
            entity = pricingDecisionRepository.save(entity);
        }

        return toPricingDecisionDto(entity);
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required for Hirr Credits pricing operations");
        }
        return principal;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.SUPER_ADMIN;
    }

    private void assertPlatformAdmin(UserPrincipal principal, String message) {
        if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException(message);
        }
    }

    private void authorizePricingPolicyManagement(
            UserPrincipal principal,
            Long companyId,
            Boolean platformWideRestriction
    ) {
        if (Boolean.TRUE.equals(platformWideRestriction) && !isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Only platform administrators can configure platform-wide pricing restrictions");
        }
        if (companyId == null) {
            assertPlatformAdmin(principal, "Only platform administrators (ADMIN / SUPER_ADMIN) can manage platform-wide credit pricing policies");
            return;
        }
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (principal.getRole() != Role.COMPANY_OWNER && principal.getRole() != Role.COMPANY_ADMIN) {
            throw new UnauthorizedException("Only COMPANY_OWNER, COMPANY_ADMIN, or platform administrators can manage company-specific pricing overrides");
        }
        Optional<CompanyMember> member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
        if (member.isEmpty() || member.get().getStatus() != CompanyMemberStatus.ACTIVE
                || (member.get().getRole() != CompanyRole.COMPANY_OWNER && member.get().getRole() != CompanyRole.COMPANY_ADMIN)) {
            throw new UnauthorizedException("Access denied: Caller is not an authorized active administrator of company " + companyId);
        }
    }

    private void authorizeCompanyRedemptionReservation(UserPrincipal principal, Long companyId) {
        if (companyId == null) {
            throw new ReferralDomainException("ERR_COMPANY_ID_REQUIRED", "Company ID is required for company credit reservation");
        }
        if (isPlatformAdmin(principal)) {
            return;
        }
        Optional<CompanyMember> member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
        if (member.isEmpty() || member.get().getStatus() != CompanyMemberStatus.ACTIVE
                || (member.get().getRole() != CompanyRole.COMPANY_OWNER && member.get().getRole() != CompanyRole.COMPANY_ADMIN)) {
            throw new UnauthorizedException("Access denied: Caller cannot reserve company credits for company " + companyId);
        }
    }

    private void assertCanViewCompanyPricingPolicy(UserPrincipal principal, Long companyId) {
        if (companyId == null || isPlatformAdmin(principal)) {
            return;
        }
        boolean activeMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!activeMember) {
            throw new UnauthorizedException("Access denied: Caller is not an active member of company " + companyId);
        }
    }

    private void recordAudit(
            String entityType, Long entityId, Long companyId, UserPrincipal principal,
            String action, String previousState, String newState, String reason
    ) {
        HirrCreditDomainAuditLogEntity audit = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("HCDA-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .companyId(companyId)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorRole(principal != null && principal.getRole() != null ? principal.getRole().name() : "SYSTEM")
                .action(action)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .build();
        auditLogRepository.save(audit);
    }

    private CreditValuationPolicyDto toValuationPolicyDto(HirrCreditValuationPolicyEntity e) {
        return CreditValuationPolicyDto.builder()
                .id(e.getId())
                .valuationReference(e.getValuationReference())
                .valuationCode(e.getValuationCode())
                .valuationVersion(e.getValuationVersion())
                .valuationName(e.getValuationName())
                .creditDenomination(e.getCreditDenomination())
                .decimalScale(e.getDecimalScale())
                .monetaryEquivalenceForbidden(e.getMonetaryEquivalenceForbidden())
                .cashWithdrawalForbidden(e.getCashWithdrawalForbidden())
                .defaultReservationTtlMinutes(e.getDefaultReservationTtlMinutes())
                .honorReservedQuoteOnPriceChange(e.getHonorReservedQuoteOnPriceChange())
                .allowCompanyPricingOverrides(e.getAllowCompanyPricingOverrides())
                .maxSingleRedemptionCredits(e.getMaxSingleRedemptionCredits())
                .status(e.getStatus())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .description(e.getDescription())
                .idempotencyKey(e.getIdempotencyKey())
                .publishedByUserId(e.getPublishedByUserId())
                .publishedAt(e.getPublishedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private CreditRedemptionPricingPolicyDto toPricingPolicyDto(HirrCreditRedemptionPricingPolicyEntity e) {
        return CreditRedemptionPricingPolicyDto.builder()
                .id(e.getId())
                .pricingReference(e.getPricingReference())
                .policyCode(e.getPolicyCode())
                .policyVersion(e.getPolicyVersion())
                .companyId(e.getCompanyId())
                .valuationPolicyCode(e.getValuationPolicyCode())
                .priorityPrecedence(e.getPriorityPrecedence())
                .featureType(e.getFeatureType())
                .featureCode(e.getFeatureCode())
                .featureName(e.getFeatureName())
                .allowedAccountType(e.getAllowedAccountType())
                .applicablePlanCode(e.getApplicablePlanCode())
                .creditsRequired(e.getCreditsRequired())
                .minQuantity(e.getMinQuantity())
                .maxQuantity(e.getMaxQuantity())
                .promotionalDiscountPercentage(e.getPromotionalDiscountPercentage())
                .promotionalDiscountCredits(e.getPromotionalDiscountCredits())
                .allowZeroCreditPromotional(e.getAllowZeroCreditPromotional())
                .platformWideRestriction(e.getPlatformWideRestriction())
                .redemptionBlocked(e.getRedemptionBlocked())
                .allowCompanyOverride(e.getAllowCompanyOverride())
                .entitlementQuantity(e.getEntitlementQuantity())
                .entitlementDurationDays(e.getEntitlementDurationDays())
                .maxRedemptionsPerPeriod(e.getMaxRedemptionsPerPeriod())
                .requiresReservation(e.getRequiresReservation())
                .reservationTtlMinutes(e.getReservationTtlMinutes())
                .honorReservedPriceVersion(e.getHonorReservedPriceVersion())
                .status(e.getStatus())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .activationConditionsJson(e.getActivationConditionsJson())
                .rollbackFromVersion(e.getRollbackFromVersion())
                .supersededByVersion(e.getSupersededByVersion())
                .publishedByUserId(e.getPublishedByUserId())
                .publishedAt(e.getPublishedAt())
                .idempotencyKey(e.getIdempotencyKey())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private CreditPricingDecisionDto toPricingDecisionDto(HirrCreditPricingDecisionEntity e) {
        List<String> reasons = (e.getRejectionReasonsJson() != null && !e.getRejectionReasonsJson().isBlank())
                ? Arrays.asList(e.getRejectionReasonsJson().split(" \\| "))
                : List.of();
        return CreditPricingDecisionDto.builder()
                .id(e.getId())
                .decisionReference(e.getDecisionReference())
                .policyId(e.getPolicyId())
                .policyReference(e.getPolicyReference())
                .policyCode(e.getPolicyCode())
                .policyVersion(e.getPolicyVersion())
                .valuationPolicyCode(e.getValuationPolicyCode())
                .valuationPolicyVersion(e.getValuationPolicyVersion())
                .scopeResolved(e.getScopeResolved())
                .companyId(e.getCompanyId())
                .ownerUserId(e.getOwnerUserId())
                .accountType(e.getAccountType())
                .featureType(e.getFeatureType())
                .featureCode(e.getFeatureCode())
                .applicablePlanCode(e.getApplicablePlanCode())
                .quantity(e.getQuantity())
                .unitCreditPrice(e.getUnitCreditPrice())
                .grossCreditAmount(e.getGrossCreditAmount())
                .discountCreditAmount(e.getDiscountCreditAmount())
                .totalCreditRequirement(e.getTotalCreditRequirement())
                .entitlementQuantityGranted(e.getEntitlementQuantityGranted())
                .entitlementDurationDays(e.getEntitlementDurationDays())
                .eligible(Boolean.TRUE.equals(e.getEligible()))
                .eligibilityDecisionCode(e.getEligibilityDecisionCode())
                .rejectionReasons(reasons)
                .quoteStatus(e.getQuoteStatus())
                .expiresAt(e.getExpiresAt())
                .boundReservationReference(e.getBoundReservationReference())
                .idempotencyKey(e.getIdempotencyKey())
                .correlationId(e.getCorrelationId())
                .evaluatedAt(e.getEvaluatedAt())
                .build();
    }
}

