package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.CouponNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.CouponRedemptionLimitExceededException;
import com.hyrrapp.modules.billing.domain.exception.CouponValidationException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.model.DiscountCalculationResult;
import com.hyrrapp.modules.billing.domain.service.DiscountCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.CouponService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

    private final CouponRepository couponRepository;
    private final CouponRedemptionRepository couponRedemptionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final DiscountCalculator discountCalculator;
    private final BillingOwnershipGuard ownershipGuard;

    // =========================================================================
    // CUSTOMER OPERATIONS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<AvailableCouponDto> getAvailableCoupons(
            Long planId,
            BigDecimal purchaseAmount,
            BillingInterval billingInterval,
            String currency,
            Authentication auth) {
        List<CouponEntity> published = couponRepository.findByStatus(CouponStatus.PUBLISHED);
        return published.stream().map(c -> {
            CouponValidationResponse val = validateCoupon(
                    CouponValidationRequest.builder()
                            .code(c.getCode())
                            .planId(planId)
                            .purchaseAmount(purchaseAmount)
                            .billingInterval(billingInterval)
                            .currency(currency)
                            .build(),
                    auth
            );
            return AvailableCouponDto.builder()
                    .code(c.getCode())
                    .name(c.getName())
                    .description(c.getDescription())
                    .discountType(c.getDiscountType())
                    .discountValue(c.getDiscountValue())
                    .currency(c.getCurrency())
                    .minPurchaseAmount(c.getMinPurchaseAmount())
                    .validUntil(c.getValidUntil())
                    .eligible(val.isEligible())
                    .discountAmount(val.getDiscountAmount())
                    .finalAmount(val.getFinalAmount())
                    .rejectionReason(val.getRejectionReason())
                    .build();
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CouponValidationResponse validateCoupon(CouponValidationRequest request, Authentication auth) {
        if (request.getCode() == null || request.getCode().isBlank()) {
            return buildInvalidResponse("", "Coupon code cannot be blank");
        }

        String normalizedCode = request.getCode().trim().toUpperCase();
        Optional<CouponEntity> couponOpt = couponRepository.findByCodeIgnoreCase(normalizedCode);
        if (couponOpt.isEmpty()) {
            return buildInvalidResponse(normalizedCode, String.format("Coupon '%s' does not exist", normalizedCode));
        }

        CouponEntity coupon = couponOpt.get();
        LocalDateTime now = LocalDateTime.now();

        // 1. Status validation
        if (coupon.getStatus() != CouponStatus.PUBLISHED) {
            return buildInvalidResponse(normalizedCode, String.format("Coupon '%s' is not currently published (status: %s)", normalizedCode, coupon.getStatus()));
        }

        // 2. Validity dates validation
        if (coupon.getValidFrom() != null && now.isBefore(coupon.getValidFrom())) {
            return buildInvalidResponse(normalizedCode, "Coupon is not yet active");
        }
        if (coupon.getValidUntil() != null && now.isAfter(coupon.getValidUntil())) {
            return buildInvalidResponse(normalizedCode, "Coupon has expired");
        }

        // 3. Global redemption limit
        if (coupon.getGlobalRedemptionLimit() != null && coupon.getRedemptionCount() >= coupon.getGlobalRedemptionLimit()) {
            return buildInvalidResponse(normalizedCode, "Coupon has reached its maximum global redemption limit");
        }

        // 4. Plan resolution and restrictions
        SubscriptionPlanEntity plan = null;
        if (request.getPlanId() != null) {
            plan = planRepository.findById(request.getPlanId()).orElse(null);
            if (plan == null) {
                return buildInvalidResponse(normalizedCode, "Selected plan not found with ID: " + request.getPlanId());
            }

            if (coupon.getApplicablePlanIds() != null && !coupon.getApplicablePlanIds().isBlank()) {
                List<String> allowedIds = Arrays.stream(coupon.getApplicablePlanIds().split(","))
                        .map(String::trim)
                        .toList();
                if (!allowedIds.contains(plan.getId().toString())) {
                    return buildInvalidResponse(normalizedCode, "Coupon is not applicable to the selected plan: " + plan.getName());
                }
            }
        }

        // 5. Interval restrictions
        BillingInterval targetInterval = request.getBillingInterval() != null
                ? request.getBillingInterval()
                : (plan != null ? plan.getBillingInterval() : null);

        if (coupon.getApplicableInterval() != null && targetInterval != null && coupon.getApplicableInterval() != targetInterval) {
            return buildInvalidResponse(normalizedCode, String.format("Coupon is only applicable to %s billing interval", coupon.getApplicableInterval()));
        }

        // 6. Audience restrictions & account resolution
        BillingAccountEntity account = resolveBillingAccount(auth);
        PlanAudience effectiveAudience = plan != null
                ? plan.getAudience()
                : (account != null && account.getAccountType() == BillingAccountType.COMPANY ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER);

        if (coupon.getApplicableAudience() != null && coupon.getApplicableAudience() != effectiveAudience) {
            return buildInvalidResponse(normalizedCode, String.format("Coupon is exclusive to %s accounts", coupon.getApplicableAudience()));
        }

        // 7. Customer eligibility (per-customer limit & first-time check)
        if (account != null) {
            long existingCount = couponRedemptionRepository.countByCouponIdAndBillingAccountIdAndStatusIn(
                    coupon.getId(), account.getId(), List.of(RedemptionStatus.RESERVED, RedemptionStatus.APPLIED)
            );
            if (existingCount >= coupon.getPerCustomerRedemptionLimit()) {
                return buildInvalidResponse(normalizedCode, "You have already reached the redemption limit for this coupon");
            }

            if (Boolean.TRUE.equals(coupon.getFirstTimeCustomerOnly())) {
                long priorSubs = subscriptionRepository.countByBillingAccountId(account.getId());
                if (priorSubs > 0) {
                    return buildInvalidResponse(normalizedCode, "Coupon is only valid for first-time subscribers with no prior subscriptions");
                }
            }
        }

        // 8. Resolve purchase amount
        String currency = request.getCurrency() != null && !request.getCurrency().isBlank()
                ? request.getCurrency()
                : (plan != null && plan.getCurrency() != null ? plan.getCurrency() : coupon.getCurrency());

        BigDecimal purchaseAmount = request.getPurchaseAmount();
        if (purchaseAmount == null && plan != null) {
            purchaseAmount = plan.getPrice();
        }
        if (purchaseAmount == null) {
            purchaseAmount = BigDecimal.ZERO;
        }

        // 9. Calculate discount
        DiscountCalculationResult calc = discountCalculator.calculateDiscount(coupon, purchaseAmount, currency);
        if (!calc.isValid()) {
            return buildInvalidResponse(normalizedCode, calc.getRejectionReason());
        }

        return CouponValidationResponse.builder()
                .valid(true)
                .code(coupon.getCode())
                .name(coupon.getName())
                .discountType(coupon.getDiscountType())
                .discountValue(coupon.getDiscountValue())
                .originalAmount(calc.getEligibleAmount())
                .discountAmount(calc.getDiscountAmount())
                .finalAmount(calc.getFinalAmount())
                .currency(calc.getCurrency())
                .duration(coupon.getDuration())
                .durationInMonths(coupon.getDurationInMonths())
                .build();
    }

    @Override
    @Transactional
    public CouponRedemptionDto reserveCoupon(ReserveCouponRequest request, Authentication auth) {
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<CouponRedemptionEntity> existing = couponRedemptionRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                CouponRedemptionEntity r = existing.get();
                if (r.getStatus() == RedemptionStatus.RESERVED || r.getStatus() == RedemptionStatus.APPLIED) {
                    log.info("Returning existing reservation for idempotency key {}", request.getIdempotencyKey());
                    return toRedemptionDto(r);
                }
            }
        }

        CouponValidationRequest valReq = CouponValidationRequest.builder()
                .code(request.getCouponCode())
                .planId(request.getPlanId())
                .billingInterval(request.getBillingInterval())
                .purchaseAmount(request.getPurchaseAmount())
                .currency(request.getCurrency())
                .build();

        CouponValidationResponse valRes = validateCoupon(valReq, auth);
        if (!valRes.isValid()) {
            if (valRes.getRejectionReason() != null && valRes.getRejectionReason().toLowerCase().contains("limit")) {
                throw new CouponRedemptionLimitExceededException(valRes.getRejectionReason());
            }
            throw new CouponValidationException("Coupon cannot be redeemed: " + valRes.getRejectionReason());
        }

        String normalizedCode = request.getCouponCode().trim().toUpperCase();
        CouponEntity coupon = couponRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new CouponNotFoundException("Coupon not found: " + normalizedCode));

        if (coupon.getGlobalRedemptionLimit() != null && coupon.getRedemptionCount() >= coupon.getGlobalRedemptionLimit()) {
            throw new CouponRedemptionLimitExceededException("Coupon has reached its maximum global redemption capacity");
        }

        BillingAccountEntity account = resolveBillingAccount(auth);
        User actor = ownershipGuard.resolvePrincipal(auth);
        Long userId = actor != null ? actor.getId() : (account != null ? account.getUserId() : null);
        Long companyId = account != null ? account.getCompanyId() : null;
        Long billingAccountId = account != null ? account.getId() : null;

        if (billingAccountId != null) {
            long existingCount = couponRedemptionRepository.countByCouponIdAndBillingAccountIdAndStatusIn(
                    coupon.getId(), billingAccountId, List.of(RedemptionStatus.RESERVED, RedemptionStatus.APPLIED)
            );
            if (existingCount >= coupon.getPerCustomerRedemptionLimit()) {
                throw new CouponRedemptionLimitExceededException("You have already reached the redemption limit for this coupon");
            }
        }

        // Increment coupon redemption count and flush with optimistic locking (@Version)
        coupon.setRedemptionCount(coupon.getRedemptionCount() + 1);
        couponRepository.saveAndFlush(coupon);

        String redKey = "RED-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime now = LocalDateTime.now();

        CouponRedemptionEntity redemption = CouponRedemptionEntity.builder()
                .redemptionKey(redKey)
                .couponId(coupon.getId())
                .couponCode(coupon.getCode())
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .userId(userId)
                .subscriptionId(request.getSubscriptionId())
                .status(RedemptionStatus.RESERVED)
                .originalAmount(valRes.getOriginalAmount())
                .discountAmount(valRes.getDiscountAmount())
                .finalAmount(valRes.getFinalAmount())
                .currency(valRes.getCurrency())
                .idempotencyKey(request.getIdempotencyKey())
                .reservedAt(now)
                .expiresAt(now.plusMinutes(15))
                .build();

        CouponRedemptionEntity saved = couponRedemptionRepository.save(redemption);

        String targetEntityId = saved.getId() != null ? saved.getId().toString() : saved.getRedemptionKey();
        logAudit(actor != null ? actor.getEmail() : "customer", "RESERVE_COUPON", "CouponRedemption",
                targetEntityId, String.format("Reserved coupon %s for amount %s", coupon.getCode(), saved.getDiscountAmount()));

        return toRedemptionDto(saved);
    }

    @Override
    @Transactional
    public void releaseCouponReservation(String redemptionKey, String reason, Authentication auth) {
        CouponRedemptionEntity redemption = couponRedemptionRepository.findByRedemptionKey(redemptionKey)
                .orElseThrow(() -> new CouponValidationException("Redemption record not found for key: " + redemptionKey));

        User actor = ownershipGuard.resolvePrincipal(auth);
        if (actor != null && !ownershipGuard.isPlatformAdmin(actor)) {
            if (redemption.getCompanyId() != null) {
                ownershipGuard.assertCanAccessCompanyBilling(auth, redemption.getCompanyId());
            } else if (redemption.getUserId() != null && !redemption.getUserId().equals(actor.getId())) {
                throw new TenantAccessViolationException("Unauthorized to release another tenant's coupon reservation");
            } else if (redemption.getBillingAccountId() != null) {
                ownershipGuard.assertCanManageBillingAccount(auth, redemption.getBillingAccountId());
            }
        }

        if (redemption.getStatus() == RedemptionStatus.RESERVED) {
            redemption.setStatus(RedemptionStatus.RELEASED);
            redemption.setReleasedAt(LocalDateTime.now());
            redemption.setReleaseReason(reason != null ? reason : "User abandoned checkout");
            couponRedemptionRepository.save(redemption);

            // Restore available capacity
            couponRepository.findById(redemption.getCouponId()).ifPresent(coupon -> {
                if (coupon.getRedemptionCount() > 0) {
                    coupon.setRedemptionCount(coupon.getRedemptionCount() - 1);
                    couponRepository.saveAndFlush(coupon);
                }
            });

            logAudit(actor != null ? actor.getEmail() : "system", "RELEASE_COUPON", "CouponRedemption",
                    redemption.getId().toString(), "Released reservation: " + redemption.getReleaseReason());
        }
    }

    @Override
    @Transactional
    public void finalizeCouponRedemption(String redemptionKey, Long transactionId, Long invoiceId, Long subscriptionId) {
        CouponRedemptionEntity redemption = couponRedemptionRepository.findByRedemptionKey(redemptionKey)
                .orElseThrow(() -> new CouponValidationException("Redemption record not found for key: " + redemptionKey));

        if (redemption.getStatus() != RedemptionStatus.RESERVED) {
            throw new CouponValidationException("Cannot finalize coupon redemption in status: " + redemption.getStatus());
        }

        // Mandatory Zero Fake Payments Rule:
        // If final amount is positive, transactionId and invoiceId must be verified
        if (redemption.getFinalAmount() != null && redemption.getFinalAmount().compareTo(BigDecimal.ZERO) > 0) {
            if (transactionId == null || invoiceId == null) {
                throw new CouponValidationException("Positive payable amount requires verified payment transaction and invoice before finalization");
            }
        }

        redemption.setStatus(RedemptionStatus.APPLIED);
        redemption.setTransactionId(transactionId);
        redemption.setInvoiceId(invoiceId);
        redemption.setSubscriptionId(subscriptionId);
        redemption.setAppliedAt(LocalDateTime.now());
        couponRedemptionRepository.save(redemption);

        logAudit("system", "APPLY_COUPON", "CouponRedemption",
                redemption.getId().toString(), "Finalized coupon redemption for subscription " + subscriptionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CouponRedemptionDto> getCustomerRedemptions(Authentication auth) {
        BillingAccountEntity account = resolveBillingAccount(auth);
        if (account == null) {
            return Collections.emptyList();
        }
        return couponRedemptionRepository.findAllByBillingAccountIdOrderByCreatedAtDesc(account.getId())
                .stream()
                .map(this::toRedemptionDto)
                .toList();
    }

    // =========================================================================
    // SUPER ADMIN OPERATIONS
    // =========================================================================

    @Override
    @Transactional
    public CouponDto createCoupon(CreateCouponRequest request, String actorEmail) {
        String normalizedCode = request.getCode().trim().toUpperCase();
        if (couponRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new CouponValidationException("A coupon with code '" + normalizedCode + "' already exists");
        }

        CouponEntity coupon = CouponEntity.builder()
                .code(normalizedCode)
                .name(request.getName().trim())
                .description(request.getDescription())
                .discountType(request.getDiscountType())
                .discountValue(request.getDiscountValue())
                .currency(request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : "INR")
                .maxDiscountAmount(request.getMaxDiscountAmount())
                .minPurchaseAmount(request.getMinPurchaseAmount() != null ? request.getMinPurchaseAmount() : BigDecimal.ZERO)
                .status(CouponStatus.DRAFT)
                .duration(request.getDuration() != null ? request.getDuration() : CouponDuration.ONCE)
                .durationInMonths(request.getDurationInMonths())
                .globalRedemptionLimit(request.getGlobalRedemptionLimit())
                .perCustomerRedemptionLimit(request.getPerCustomerRedemptionLimit() != null ? request.getPerCustomerRedemptionLimit() : 1)
                .applicablePlanIds(request.getApplicablePlanIds())
                .applicableInterval(request.getApplicableInterval())
                .applicableAudience(request.getApplicableAudience())
                .firstTimeCustomerOnly(Boolean.TRUE.equals(request.getFirstTimeCustomerOnly()))
                .validFrom(request.getValidFrom())
                .validUntil(request.getValidUntil())
                .createdBy(actorEmail)
                .updatedBy(actorEmail)
                .build();

        CouponEntity saved = couponRepository.save(coupon);

        logAudit(actorEmail, "CREATE_COUPON", "Coupon", saved.getId().toString(),
                String.format("Created coupon %s (%s)", saved.getCode(), saved.getDiscountType()));

        return toCouponDto(saved);
    }

    @Override
    @Transactional
    public CouponDto updateCoupon(Long couponId, UpdateCouponRequest request, String actorEmail) {
        CouponEntity coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new CouponNotFoundException("Coupon not found with ID: " + couponId));

        if (coupon.getStatus() == CouponStatus.PUBLISHED) {
            log.info("Updating published coupon {}. Preserving financial audit safety.", coupon.getCode());
        }

        if (request.getName() != null) coupon.setName(request.getName().trim());
        if (request.getDescription() != null) coupon.setDescription(request.getDescription());
        if (request.getDiscountType() != null) coupon.setDiscountType(request.getDiscountType());
        if (request.getDiscountValue() != null) coupon.setDiscountValue(request.getDiscountValue());
        if (request.getMaxDiscountAmount() != null) coupon.setMaxDiscountAmount(request.getMaxDiscountAmount());
        if (request.getMinPurchaseAmount() != null) coupon.setMinPurchaseAmount(request.getMinPurchaseAmount());
        if (request.getDuration() != null) coupon.setDuration(request.getDuration());
        if (request.getDurationInMonths() != null) coupon.setDurationInMonths(request.getDurationInMonths());
        if (request.getGlobalRedemptionLimit() != null) coupon.setGlobalRedemptionLimit(request.getGlobalRedemptionLimit());
        if (request.getPerCustomerRedemptionLimit() != null) coupon.setPerCustomerRedemptionLimit(request.getPerCustomerRedemptionLimit());
        if (request.getApplicablePlanIds() != null) coupon.setApplicablePlanIds(request.getApplicablePlanIds());
        if (request.getApplicableInterval() != null) coupon.setApplicableInterval(request.getApplicableInterval());
        if (request.getApplicableAudience() != null) coupon.setApplicableAudience(request.getApplicableAudience());
        if (request.getFirstTimeCustomerOnly() != null) coupon.setFirstTimeCustomerOnly(request.getFirstTimeCustomerOnly());
        if (request.getValidFrom() != null) coupon.setValidFrom(request.getValidFrom());
        if (request.getValidUntil() != null) coupon.setValidUntil(request.getValidUntil());
        coupon.setUpdatedBy(actorEmail);

        CouponEntity saved = couponRepository.save(coupon);

        logAudit(actorEmail, "UPDATE_COUPON", "Coupon", saved.getId().toString(),
                "Updated coupon configuration for " + saved.getCode());

        return toCouponDto(saved);
    }

    @Override
    @Transactional
    public CouponDto publishCoupon(Long couponId, String actorEmail) {
        CouponEntity coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new CouponNotFoundException("Coupon not found with ID: " + couponId));

        if (coupon.getDiscountValue() == null || coupon.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CouponValidationException("Cannot publish coupon with zero or negative discount value");
        }
        if (coupon.getValidUntil() != null && coupon.getValidUntil().isBefore(LocalDateTime.now())) {
            throw new CouponValidationException("Cannot publish coupon whose expiration date is already in the past");
        }

        coupon.setStatus(CouponStatus.PUBLISHED);
        coupon.setUpdatedBy(actorEmail);
        CouponEntity saved = couponRepository.save(coupon);

        logAudit(actorEmail, "PUBLISH_COUPON", "Coupon", saved.getId().toString(),
                "Published coupon " + saved.getCode());

        return toCouponDto(saved);
    }

    @Override
    @Transactional
    public CouponDto disableCoupon(Long couponId, String actorEmail) {
        CouponEntity coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new CouponNotFoundException("Coupon not found with ID: " + couponId));

        coupon.setStatus(CouponStatus.DISABLED);
        coupon.setUpdatedBy(actorEmail);
        CouponEntity saved = couponRepository.save(coupon);

        logAudit(actorEmail, "DISABLE_COUPON", "Coupon", saved.getId().toString(),
                "Disabled coupon " + saved.getCode());

        return toCouponDto(saved);
    }

    @Override
    @Transactional
    public void deleteCoupon(Long couponId, String actorEmail) {
        CouponEntity coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new CouponNotFoundException("Coupon not found with ID: " + couponId));

        var redemptions = couponRedemptionRepository.findByCouponIdOrderByCreatedAtDesc(couponId);
        log.info("Deleting coupon id={}, code='{}', redemptions={}, requested by {}",
                couponId, coupon.getCode(), redemptions != null ? redemptions.size() : 0, actorEmail);

        if (redemptions != null && !redemptions.isEmpty()) {
            coupon.setStatus(CouponStatus.DISABLED);
            coupon.setUpdatedBy(actorEmail);
            couponRepository.save(coupon);
            logAudit(actorEmail, "ARCHIVE_COUPON", "Coupon", coupon.getId().toString(),
                    "Archived coupon " + coupon.getCode() + " with active redemptions");
        } else {
            couponRepository.delete(coupon);
            logAudit(actorEmail, "DELETE_COUPON", "Coupon", String.valueOf(couponId),
                    "Permanently deleted coupon " + coupon.getCode());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CouponDto getCouponById(Long couponId) {
        CouponEntity coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new CouponNotFoundException("Coupon not found with ID: " + couponId));
        return toCouponDto(coupon);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CouponDto> listCoupons(CouponStatus status, String search, Pageable pageable) {
        Page<CouponEntity> page;
        if (status != null && search != null && !search.isBlank()) {
            page = couponRepository.findByStatusAndCodeContainingIgnoreCase(status, search.trim(), pageable);
        } else if (status != null) {
            page = couponRepository.findByStatus(status, pageable);
        } else if (search != null && !search.isBlank()) {
            page = couponRepository.findByCodeContainingIgnoreCase(search.trim(), pageable);
        } else {
            page = couponRepository.findAll(pageable);
        }
        return page.map(this::toCouponDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CouponRedemptionDto> listCouponRedemptions(Long couponId) {
        return couponRedemptionRepository.findByCouponIdOrderByCreatedAtDesc(couponId)
                .stream()
                .map(this::toRedemptionDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getCouponStats() {
        long total = couponRepository.count();
        long published = couponRepository.countByStatus(CouponStatus.PUBLISHED);
        long draft = couponRepository.countByStatus(CouponStatus.DRAFT);
        long disabled = couponRepository.countByStatus(CouponStatus.DISABLED);
        long redemptions = couponRedemptionRepository.countByStatus(RedemptionStatus.APPLIED);
        BigDecimal totalDiscount = couponRedemptionRepository.calculateTotalDiscountAwarded();

        return Map.of(
                "totalCoupons", total,
                "publishedCoupons", published,
                "draftCoupons", draft,
                "disabledCoupons", disabled,
                "totalRedemptions", redemptions,
                "totalDiscountGranted", totalDiscount != null ? totalDiscount : BigDecimal.ZERO
        );
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private BillingAccountEntity resolveBillingAccount(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        String email = auth.getName();
        return billingAccountRepository.findByUserEmail(email).orElse(null);
    }

    private CouponValidationResponse buildInvalidResponse(String code, String reason) {
        return CouponValidationResponse.builder()
                .valid(false)
                .code(code)
                .rejectionReason(reason)
                .discountAmount(BigDecimal.ZERO)
                .finalAmount(BigDecimal.ZERO)
                .build();
    }

    private CouponDto toCouponDto(CouponEntity c) {
        return CouponDto.builder()
                .id(c.getId())
                .code(c.getCode())
                .name(c.getName())
                .description(c.getDescription())
                .discountType(c.getDiscountType())
                .discountValue(c.getDiscountValue())
                .currency(c.getCurrency())
                .maxDiscountAmount(c.getMaxDiscountAmount())
                .minPurchaseAmount(c.getMinPurchaseAmount())
                .status(c.getStatus())
                .duration(c.getDuration())
                .durationInMonths(c.getDurationInMonths())
                .globalRedemptionLimit(c.getGlobalRedemptionLimit())
                .redemptionCount(c.getRedemptionCount())
                .perCustomerRedemptionLimit(c.getPerCustomerRedemptionLimit())
                .applicablePlanIds(c.getApplicablePlanIds())
                .applicableInterval(c.getApplicableInterval())
                .applicableAudience(c.getApplicableAudience())
                .firstTimeCustomerOnly(c.getFirstTimeCustomerOnly())
                .validFrom(c.getValidFrom())
                .validUntil(c.getValidUntil())
                .createdBy(c.getCreatedBy())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private CouponRedemptionDto toRedemptionDto(CouponRedemptionEntity r) {
        return CouponRedemptionDto.builder()
                .redemptionKey(r.getRedemptionKey())
                .couponId(r.getCouponId())
                .couponCode(r.getCouponCode())
                .billingAccountId(r.getBillingAccountId())
                .companyId(r.getCompanyId())
                .userId(r.getUserId())
                .subscriptionId(r.getSubscriptionId())
                .transactionId(r.getTransactionId())
                .invoiceId(r.getInvoiceId())
                .status(r.getStatus())
                .originalAmount(r.getOriginalAmount())
                .discountAmount(r.getDiscountAmount())
                .finalAmount(r.getFinalAmount())
                .currency(r.getCurrency())
                .reservedAt(r.getReservedAt())
                .expiresAt(r.getExpiresAt())
                .appliedAt(r.getAppliedAt())
                .releasedAt(r.getReleasedAt())
                .releaseReason(r.getReleaseReason())
                .build();
    }

    private void logAudit(String actor, String action, String targetEntity, String targetEntityId, String details) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorEmail(actor)
                    .action(action)
                    .targetEntity(targetEntity)
                    .targetEntityId(targetEntityId)
                    .safeSummary(details)
                    .outcome("SUCCESS")
                    .severity("INFO")
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Failed to write coupon audit log: {}", ex.getMessage());
        }
    }
}
