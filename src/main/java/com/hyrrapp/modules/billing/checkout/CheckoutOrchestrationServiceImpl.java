package com.hyrrapp.modules.billing.checkout;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentOrderRequest;
import com.hyrrapp.modules.billing.payment.PaymentOrderResult;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.CouponService;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
public class CheckoutOrchestrationServiceImpl implements CheckoutOrchestrationService {

    private final CheckoutSessionRepository checkoutSessionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final PricingEngineService pricingEngineService;
    private final CouponService couponService;
    private final CouponRedemptionRepository couponRedemptionRepository;
    private final SubscriptionPlanChangeService planChangeService;
    private final PlanCatalogService planCatalogService;
    private final PaymentProviderRegistry providerRegistry;
    private final BillingNotificationService billingNotificationService;
    private final SuperAdminBillingService superAdminBillingService;
    private final BillingAuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.billing.security.verification.PaymentVerificationService paymentVerificationService;
    private final com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard subscriptionActivationGuard;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.tax.service.TaxCalculationService taxCalculationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.risk.RiskEvaluationService riskEvaluationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.InvoiceRepository invoiceRepository;

    public void setIdempotencyService(com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    public void setEntitlementProvisioningService(com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService) {
        this.entitlementProvisioningService = entitlementProvisioningService;
    }

    public void setTaxCalculationService(com.hyrrapp.modules.billing.tax.service.TaxCalculationService taxCalculationService) {
        this.taxCalculationService = taxCalculationService;
    }

    public void setRiskEvaluationService(com.hyrrapp.modules.billing.risk.RiskEvaluationService riskEvaluationService) {
        this.riskEvaluationService = riskEvaluationService;
    }

    public void setInvoiceRepository(com.hyrrapp.modules.billing.repository.InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    private static final int DEFAULT_EXPIRY_MINUTES = 30;

    public CheckoutOrchestrationServiceImpl(
            CheckoutSessionRepository checkoutSessionRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            SubscriptionPlanRepository planRepository,
            SubscriptionRepository subscriptionRepository,
            BillingAccountRepository billingAccountRepository,
            BillingOwnershipGuard billingOwnershipGuard,
            PricingEngineService pricingEngineService,
            CouponService couponService,
            CouponRedemptionRepository couponRedemptionRepository,
            SubscriptionPlanChangeService planChangeService,
            PlanCatalogService planCatalogService,
            PaymentProviderRegistry providerRegistry,
            BillingNotificationService billingNotificationService,
            SuperAdminBillingService superAdminBillingService,
            BillingAuditLogRepository auditLogRepository,
            ObjectMapper objectMapper
    ) {
        this(checkoutSessionRepository, paymentTransactionRepository, planRepository, subscriptionRepository,
                billingAccountRepository, billingOwnershipGuard, pricingEngineService, couponService,
                couponRedemptionRepository, planChangeService, planCatalogService, providerRegistry,
                billingNotificationService, superAdminBillingService, auditLogRepository, objectMapper, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CheckoutOrchestrationServiceImpl(
            CheckoutSessionRepository checkoutSessionRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            SubscriptionPlanRepository planRepository,
            SubscriptionRepository subscriptionRepository,
            BillingAccountRepository billingAccountRepository,
            BillingOwnershipGuard billingOwnershipGuard,
            PricingEngineService pricingEngineService,
            CouponService couponService,
            CouponRedemptionRepository couponRedemptionRepository,
            SubscriptionPlanChangeService planChangeService,
            PlanCatalogService planCatalogService,
            PaymentProviderRegistry providerRegistry,
            BillingNotificationService billingNotificationService,
            SuperAdminBillingService superAdminBillingService,
            BillingAuditLogRepository auditLogRepository,
            ObjectMapper objectMapper,
            com.hyrrapp.modules.billing.security.verification.PaymentVerificationService paymentVerificationService,
            com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard subscriptionActivationGuard
    ) {
        this.checkoutSessionRepository = checkoutSessionRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.billingAccountRepository = billingAccountRepository;
        this.billingOwnershipGuard = billingOwnershipGuard;
        this.pricingEngineService = pricingEngineService;
        this.couponService = couponService;
        this.couponRedemptionRepository = couponRedemptionRepository;
        this.planChangeService = planChangeService;
        this.planCatalogService = planCatalogService;
        this.providerRegistry = providerRegistry;
        this.billingNotificationService = billingNotificationService;
        this.superAdminBillingService = superAdminBillingService;
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
        this.paymentVerificationService = paymentVerificationService != null
                ? paymentVerificationService
                : new com.hyrrapp.modules.billing.security.verification.PaymentVerificationServiceImpl(
                        paymentTransactionRepository, checkoutSessionRepository, providerRegistry, billingOwnershipGuard,
                        new com.hyrrapp.modules.billing.service.RazorpayHelperService(), auditLogRepository);
        this.subscriptionActivationGuard = subscriptionActivationGuard != null
                ? subscriptionActivationGuard
                : new com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard();
    }

    @Override
    @Transactional
    public CheckoutPreviewResponse previewCheckout(CheckoutPreviewRequest request, Authentication auth) {
        if (request == null || request.getPlanId() == null) {
            throw new IllegalArgumentException("Plan ID must not be null");
        }

        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        BillingAccountEntity account = resolveBillingAccountForActor(actor, request.getBillingAccountId(), auth);

        SubscriptionPlanEntity plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription plan not found: " + request.getPlanId()));

        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : BillingInterval.MONTHLY;
        int seats = request.getSeatQuantity() != null && request.getSeatQuantity() > 0 ? request.getSeatQuantity() : 1;

        // Resolve Price
        PlanPriceSnapshot priceSnapshot = pricingEngineService.resolvePrice(plan.getId(), LocalDateTime.now(), plan.getCurrency(), interval);
        BigDecimal basePrice = priceSnapshot.getAmount();
        BigDecimal baseAmount = basePrice;
        if (interval == BillingInterval.ANNUAL) {
            baseAmount = basePrice.multiply(BigDecimal.valueOf(12)).multiply(new BigDecimal("0.80")).setScale(2, RoundingMode.HALF_UP);
        }

        // Seat multiplier for company audience
        BigDecimal seatUnitPrice = BigDecimal.ZERO;
        BigDecimal seatTotalAmount = BigDecimal.ZERO;
        if (plan.getAudience() == PlanAudience.COMPANY && seats > 1) {
            seatUnitPrice = basePrice.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
            int additionalSeats = seats - 1;
            BigDecimal seatDurationMult = interval == BillingInterval.ANNUAL ? BigDecimal.valueOf(12).multiply(new BigDecimal("0.80")) : BigDecimal.ONE;
            seatTotalAmount = seatUnitPrice.multiply(BigDecimal.valueOf(additionalSeats)).multiply(seatDurationMult).setScale(2, RoundingMode.HALF_UP);
            baseAmount = baseAmount.add(seatTotalAmount);
        }

        // Coupon preview (without burning reservation)
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal amountAfterDiscount = baseAmount;
        boolean couponApplied = false;
        String couponMsg = null;

        if (request.getCouponCode() != null && !request.getCouponCode().isBlank()) {
            try {
                CouponValidationResponse valRes = couponService.validateCoupon(CouponValidationRequest.builder()
                        .couponCode(request.getCouponCode().trim().toUpperCase())
                        .planId(plan.getId())
                        .purchaseAmount(baseAmount)
                        .billingInterval(interval)
                        .currency(plan.getCurrency())
                        .build(), auth);

                if (valRes.isEligible()) {
                    discountAmount = valRes.getDiscountAmount();
                    amountAfterDiscount = valRes.getFinalAmount();
                    couponApplied = true;
                    couponMsg = "Coupon " + valRes.getCouponCode() + " applied! Saved " + plan.getCurrency() + " " + discountAmount;
                } else {
                    couponMsg = valRes.getRejectionReason();
                }
            } catch (Exception ex) {
                couponMsg = "Coupon could not be validated: " + ex.getMessage();
            }
        }

        // Tax preview
        BigDecimal taxRate = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;
        BigDecimal finalPayableAmount = amountAfterDiscount;

        var taxQuote = calculateTaxQuote(account.getId(), plan.getCurrency(), baseAmount, discountAmount);
        taxRate = taxQuote.getEffectiveTaxRate();
        taxAmount = taxQuote.getTotalTaxAmount();
        finalPayableAmount = taxQuote.getFinalTotalAmount();

        // If amount is zero (e.g. 100% coupon or free plan)
        boolean zeroPayment = finalPayableAmount.compareTo(BigDecimal.ZERO) <= 0;
        if (zeroPayment) {
            finalPayableAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        LocalDateTime nextRenewal = interval == BillingInterval.ANNUAL
                ? LocalDateTime.now().plusYears(1)
                : LocalDateTime.now().plusMonths(1);

        return CheckoutPreviewResponse.builder()
                .planId(plan.getId())
                .planName(plan.getName())
                .planCode(plan.getCode())
                .audience(plan.getAudience())
                .billingInterval(interval)
                .currency(plan.getCurrency())
                .basePrice(basePrice)
                .baseAmount(baseAmount)
                .seatQuantity(seats)
                .seatUnitPrice(seatUnitPrice)
                .seatTotalAmount(seatTotalAmount)
                .couponCode(request.getCouponCode())
                .couponApplied(couponApplied)
                .discountAmount(discountAmount)
                .couponMessage(couponMsg)
                .taxRate(taxRate)
                .taxAmount(taxAmount)
                .finalPayableAmount(finalPayableAmount)
                .zeroPaymentRequired(zeroPayment)
                .trialPeriodDays(plan.getTrialPeriodDays() != null ? plan.getTrialPeriodDays() : 0)
                .nextBillingDate(nextRenewal.format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE))
                .cancellationPolicy("Cancel online anytime with 1-click in Account Settings before renewal date.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutConfirmationDto getCheckoutConfirmation(String checkoutReference, Authentication auth) {
        CheckoutSessionEntity session = checkoutSessionRepository.findByCheckoutReference(checkoutReference)
                .orElseThrow(() -> new IllegalArgumentException("Checkout session not found: " + checkoutReference));

        billingOwnershipGuard.assertCanAccessBillingAccount(auth, session.getBillingAccountId());

        SubscriptionEntity sub = null;
        if (session.getSubscriptionId() != null) {
            sub = subscriptionRepository.findById(session.getSubscriptionId()).orElse(null);
        }

        PaymentTransactionEntity tx = null;
        if (session.getPaymentTransactionId() != null) {
            tx = paymentTransactionRepository.findById(session.getPaymentTransactionId()).orElse(null);
        }

        BillingAccountEntity account = billingAccountRepository.findById(session.getBillingAccountId()).orElse(null);

        Long invoiceId = null;
        String invoiceNumber = null;
        String invoiceUrl = null;
        if (invoiceRepository != null && session.getPaymentTransactionId() != null) {
            var invOpt = invoiceRepository.findByTransactionId(session.getPaymentTransactionId());
            if (invOpt.isPresent()) {
                var inv = invOpt.get();
                invoiceId = inv.getId();
                invoiceNumber = inv.getInvoiceNumber();
                invoiceUrl = "/api/v1/billing/customer/invoices/" + inv.getId() + "/download";
            }
        }
        if (invoiceNumber == null && session.getStatus() == CheckoutStatus.COMPLETED) {
            invoiceNumber = "INV-" + session.getCheckoutReference().substring(Math.max(0, session.getCheckoutReference().length() - 8));
        }

        LocalDateTime periodStart = sub != null ? sub.getCurrentPeriodStart() : session.getCreatedAt();
        LocalDateTime periodEnd = sub != null ? sub.getCurrentPeriodEnd() : (session.getBillingInterval() == BillingInterval.ANNUAL ? session.getCreatedAt().plusYears(1) : session.getCreatedAt().plusMonths(1));
        String nextBillingDate = periodEnd != null ? periodEnd.format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE) : null;

        return CheckoutConfirmationDto.builder()
                .checkoutReference(session.getCheckoutReference())
                .checkoutStatus(session.getStatus())
                .verified(session.getStatus() == CheckoutStatus.COMPLETED)
                .subscriptionId(sub != null ? sub.getId() : session.getSubscriptionId())
                .subscriptionReference(sub != null ? "SUB-" + sub.getId() : (session.getSubscriptionId() != null ? "SUB-" + session.getSubscriptionId() : null))
                .subscriptionStatus(sub != null ? sub.getStatus() : null)
                .planName(session.getPlanName())
                .planCode(session.getPlanCode())
                .billingInterval(session.getBillingInterval())
                .billingAccountId(session.getBillingAccountId())
                .billingAccountName(account != null ? account.getBillingName() : null)
                .accountType(account != null ? account.getAccountType() : null)
                .paymentTransactionId(session.getPaymentTransactionId())
                .transactionNo(tx != null ? tx.getTransactionNo() : null)
                .providerPaymentId(tx != null ? tx.getProviderPaymentId() : null)
                .amountPaid(session.getPayableAmount())
                .currency(session.getCurrency())
                .invoiceId(invoiceId)
                .invoiceNumber(invoiceNumber)
                .invoiceDownloadUrl(invoiceUrl)
                .currentPeriodStart(periodStart)
                .currentPeriodEnd(periodEnd)
                .nextBillingDate(nextBillingDate)
                .cancellable(true)
                .message("Your subscription is active and ready to use.")
                .build();
    }

    @Override
    @Transactional
    public CheckoutSessionDto createCheckoutSession(CreateCheckoutSessionRequest request, Authentication auth) {
        if (request == null || request.getPlanId() == null) {
            throw new IllegalArgumentException("Plan ID must not be null");
        }

        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        // 1. Resolve multi-tenant BillingAccountEntity
        BillingAccountEntity account = resolveBillingAccountForActor(actor, request.getBillingAccountId(), auth);

        // 2. Resolve Plan
        SubscriptionPlanEntity plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription plan not found: " + request.getPlanId()));

        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : BillingInterval.MONTHLY;
        CheckoutOperationType operationType = request.getOperationType() != null ? request.getOperationType() : CheckoutOperationType.NEW_SUBSCRIPTION;

        // 3. Resolve Effective Plan Version
        Long planVersionId = request.getPlanVersionId();
        if (planVersionId == null) {
            try {
                PlanVersionEntity effVer = planCatalogService.resolveEffectiveVersionForSubscription(plan.getId());
                if (effVer != null) {
                    planVersionId = effVer.getId();
                }
            } catch (Exception ex) {
                log.debug("No distinct plan version found for plan {}, using base definition", plan.getId());
            }
        }

        // 4. Resolve Base Price & Financial Adjustments (Authoritative)
        BigDecimal basePrice;
        BigDecimal baseAmount;
        BigDecimal prorationCredit = BigDecimal.ZERO;
        BigDecimal prorationDebit = BigDecimal.ZERO;
        BigDecimal prorationNet = BigDecimal.ZERO;

        if (operationType == CheckoutOperationType.PLAN_CHANGE && request.getSubscriptionId() != null) {
            SubscriptionEntity sub = subscriptionRepository.findById(request.getSubscriptionId())
                    .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + request.getSubscriptionId()));
            billingOwnershipGuard.assertCanManageBillingAccount(auth, sub.getBillingAccountId());

            PlanChangePreviewDto preview = planChangeService.previewPlanChange(sub.getId(),
                    PlanChangePreviewRequest.builder()
                            .targetPlanId(plan.getId())
                            .targetPlanVersionId(planVersionId)
                            .build(), auth);

            basePrice = preview.getTargetPrice();
            prorationCredit = preview.getProratedUnusedAmount();
            prorationDebit = preview.getProratedChargeAmount();
            prorationNet = preview.getNetAmountDue();
            baseAmount = prorationNet != null ? prorationNet.max(BigDecimal.ZERO) : BigDecimal.ZERO;
        } else {
            PlanPriceSnapshot priceSnapshot = pricingEngineService.resolvePrice(plan.getId(), LocalDateTime.now(), plan.getCurrency(), interval);
            basePrice = priceSnapshot.getAmount();
            baseAmount = basePrice;
            if (interval == BillingInterval.ANNUAL) {
                baseAmount = basePrice.multiply(BigDecimal.valueOf(12)).multiply(new BigDecimal("0.80")).setScale(2, RoundingMode.HALF_UP);
            }
            if (plan.getAudience() == PlanAudience.COMPANY && request.getSeatQuantity() != null && request.getSeatQuantity() > 1) {
                BigDecimal seatUnitPrice = basePrice.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
                int additionalSeats = request.getSeatQuantity() - 1;
                BigDecimal seatDurationMult = interval == BillingInterval.ANNUAL ? BigDecimal.valueOf(12).multiply(new BigDecimal("0.80")) : BigDecimal.ONE;
                BigDecimal seatTotalAmount = seatUnitPrice.multiply(BigDecimal.valueOf(additionalSeats)).multiply(seatDurationMult).setScale(2, RoundingMode.HALF_UP);
                baseAmount = baseAmount.add(seatTotalAmount);
            }
        }

        // 5. Idempotency Check & Fingerprint Validation
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            if (idempotencyService != null) {
                String scope = "ACCOUNT:" + account.getId();
                final BigDecimal finalBaseAmount = baseAmount;
                final BigDecimal finalBasePrice = basePrice;
                final BigDecimal finalProrationCredit = prorationCredit;
                final BigDecimal finalProrationDebit = prorationDebit;
                final BigDecimal finalProrationNet = prorationNet;
                final Long finalPlanVersionId = planVersionId;
                return idempotencyService.execute(
                        request.getIdempotencyKey(),
                        scope,
                        account.getId(),
                        com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType.CHECKOUT_CREATE,
                        request,
                        CheckoutSessionDto.class,
                        () -> doCreateCheckoutSession(request, actor, account, plan, interval, operationType,
                                finalPlanVersionId, finalBasePrice, finalBaseAmount, finalProrationCredit,
                                finalProrationDebit, finalProrationNet, auth)
                );
            } else {
                Optional<CheckoutSessionEntity> existing = checkoutSessionRepository
                        .findByIdempotencyKeyAndBillingAccountId(request.getIdempotencyKey(), account.getId());
                if (existing.isPresent()) {
                    CheckoutSessionEntity session = existing.get();
                    if (session.getStatus() == CheckoutStatus.CREATED
                            || session.getStatus() == CheckoutStatus.PRICING_CONFIRMED
                            || session.getStatus() == CheckoutStatus.PAYMENT_PENDING
                            || session.getStatus() == CheckoutStatus.COMPLETED) {
                        log.info("Idempotent checkout hit: returning existing session {}", session.getCheckoutReference());
                        return mapToDto(session);
                    }
                }
            }
        }

        return doCreateCheckoutSession(request, actor, account, plan, interval, operationType,
                planVersionId, basePrice, baseAmount, prorationCredit, prorationDebit, prorationNet, auth);
    }

    private CheckoutSessionDto doCreateCheckoutSession(
            CreateCheckoutSessionRequest request,
            User actor,
            BillingAccountEntity account,
            SubscriptionPlanEntity plan,
            BillingInterval interval,
            CheckoutOperationType operationType,
            Long planVersionId,
            BigDecimal basePrice,
            BigDecimal baseAmount,
            BigDecimal prorationCredit,
            BigDecimal prorationDebit,
            BigDecimal prorationNet,
            Authentication auth
    ) {
        // Coupon Validation & Reservation
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal payableAmount = baseAmount;
        String couponCode = null;

        if (request.getCouponCode() != null && !request.getCouponCode().isBlank()) {
            CouponValidationResponse valRes = couponService.validateCoupon(CouponValidationRequest.builder()
                    .couponCode(request.getCouponCode().trim().toUpperCase())
                    .planId(plan.getId())
                    .purchaseAmount(baseAmount)
                    .billingInterval(interval)
                    .currency(plan.getCurrency())
                    .build(), auth);

            if (valRes.isEligible()) {
                discountAmount = valRes.getDiscountAmount();
                payableAmount = valRes.getFinalAmount();
                couponCode = valRes.getCouponCode();

                // Reserve the coupon for this checkout session
                couponService.reserveCoupon(ReserveCouponRequest.builder()
                        .couponCode(couponCode)
                        .planId(plan.getId())
                        .purchaseAmount(baseAmount)
                        .billingInterval(interval)
                        .currency(plan.getCurrency())
                        .idempotencyKey(request.getIdempotencyKey())
                        .build(), auth);
            } else {
                log.warn("Coupon {} validation failed for checkout: {}", request.getCouponCode(), valRes.getRejectionReason());
            }
        }

        // Resolve Payment Provider
        PaymentProviderType provider = request.getProvider() != null
                ? request.getProvider()
                : providerRegistry.getDefaultAdapter().getProviderType();

        // Calculate Authoritative Tax Quote via Module 24 TaxCalculationService
        var taxQuote = calculateTaxQuote(account.getId(), plan.getCurrency(), baseAmount, discountAmount);
        BigDecimal calculatedTaxRate = taxQuote.getEffectiveTaxRate();
        BigDecimal calculatedTaxAmount = taxQuote.getTotalTaxAmount();
        BigDecimal finalPayableAmount = taxQuote.getFinalTotalAmount();

        // Construct Immutable Pricing Snapshot
        CheckoutPricingSnapshot snapshot = CheckoutPricingSnapshot.builder()
                .planId(plan.getId())
                .planVersionId(planVersionId)
                .planCode(plan.getCode())
                .planName(plan.getName())
                .billingInterval(interval)
                .currency(plan.getCurrency())
                .basePrice(basePrice)
                .baseAmount(baseAmount)
                .couponCode(couponCode)
                .discountAmount(discountAmount)
                .prorationCredit(prorationCredit)
                .prorationDebit(prorationDebit)
                .prorationNetAdjustment(prorationNet)
                .taxRate(calculatedTaxRate)
                .taxAmount(calculatedTaxAmount)
                .payableAmount(finalPayableAmount)
                .effectiveAt(LocalDateTime.now())
                .termsHash(UUID.randomUUID().toString().substring(0, 8))
                .build();

        String snapshotJson = serializeSnapshot(snapshot);

        // Persist CheckoutSessionEntity
        String checkoutRef = "CHK-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        CheckoutSessionEntity entity = CheckoutSessionEntity.builder()
                .checkoutReference(checkoutRef)
                .billingAccountId(account.getId())
                .userId(account.getAccountType() == BillingAccountType.INDIVIDUAL ? account.getUserId() : actor.getId())
                .companyId(account.getAccountType() == BillingAccountType.COMPANY ? account.getCompanyId() : null)
                .operationType(operationType)
                .subscriptionId(request.getSubscriptionId())
                .planId(plan.getId())
                .planVersionId(planVersionId)
                .planCode(plan.getCode())
                .planName(plan.getName())
                .billingInterval(interval)
                .status(CheckoutStatus.CREATED)
                .currency(plan.getCurrency())
                .baseAmount(baseAmount)
                .discountAmount(discountAmount)
                .prorationAmount(prorationNet)
                .taxAmount(calculatedTaxAmount)
                .payableAmount(finalPayableAmount)
                .couponCode(couponCode)
                .pricingSnapshotJson(snapshotJson)
                .provider(provider)
                .idempotencyKey(request.getIdempotencyKey())
                .expiresAt(LocalDateTime.now().plusMinutes(DEFAULT_EXPIRY_MINUTES))
                .createdBy(actor.getEmail())
                .version(0L)
                .build();

        CheckoutSessionEntity saved = checkoutSessionRepository.save(entity);

        logAudit(actor.getEmail(), "CREATE_CHECKOUT_SESSION", "CheckoutSession", saved.getId().toString(),
                "Created checkout session " + checkoutRef + " for plan " + plan.getName() + ", payable: " + payableAmount + " " + plan.getCurrency(), null);

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutSessionDto getCheckoutSession(String checkoutReference, Authentication auth) {
        CheckoutSessionEntity session = findSessionByRef(checkoutReference);
        billingOwnershipGuard.assertCanManageBillingAccount(auth, session.getBillingAccountId());
        return mapToDto(session);
    }

    @Override
    @Transactional(noRollbackFor = CheckoutSessionExpiredException.class)
    public CheckoutPaymentOrderDto initiatePayment(String checkoutReference, InitiatePaymentRequest request, Authentication auth) {
        CheckoutSessionEntity session = checkoutSessionRepository.findByCheckoutReferenceForUpdate(checkoutReference)
                .orElseThrow(() -> new IllegalArgumentException("Checkout session not found: " + checkoutReference));
        billingOwnershipGuard.assertCanManageBillingAccount(auth, session.getBillingAccountId());

        // Check expiration
        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            session.setStatus(CheckoutStatus.EXPIRED);
            releaseCouponIfReserved(session, "Checkout session expired before payment initiation", auth);
            checkoutSessionRepository.save(session);
            throw new CheckoutSessionExpiredException("Checkout session has expired. Please retry.");
        }

        if (!session.getStatus().canInitiatePayment()) {
            throw new IllegalStateException("Cannot initiate payment for checkout in state: " + session.getStatus());
        }

        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentProviderType providerType = request != null && request.getProvider() != null
                ? request.getProvider()
                : session.getProvider();
        session.setProvider(providerType);

        // 1. Zero Payment Flow (e.g. 100% coupon discount or zero net proration)
        if (session.getPayableAmount().compareTo(BigDecimal.ZERO) == 0) {
            log.info("Zero-cost checkout detected for session {}", session.getCheckoutReference());

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-ZERO-" + System.currentTimeMillis())
                    .billingAccountId(session.getBillingAccountId())
                    .customerId(session.getCompanyId() != null ? session.getCompanyId() : session.getUserId())
                    .customerType(session.getCompanyId() != null ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER)
                    .customerName(actor.getName())
                    .customerEmail(actor.getEmail())
                    .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                    .planId(session.getPlanId())
                    .amount(BigDecimal.ZERO)
                    .currency(session.getCurrency())
                    .provider(PaymentProviderType.MANUAL)
                    .providerOrderId("zero_order_" + UUID.randomUUID().toString().substring(0, 8))
                    .status(TransactionStatus.SUCCEEDED)
                    .verificationOutcome(com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome.ZERO_COST_VERIFIED.name())
                    .verificationMethod("ZERO_PAYMENT_PROMO")
                    .verifiedAt(LocalDateTime.now())
                    .verifiedBy(actor.getEmail())
                    .idempotencyKey(session.getIdempotencyKey())
                    .version(0L)
                    .build();
            PaymentTransactionEntity savedTx = paymentTransactionRepository.save(tx);

            // Activate Subscription or Apply Plan Change
            SubscriptionEntity sub = fulfillSubscription(session, savedTx, actor);
            savedTx.setSubscriptionId(sub.getId());
            paymentTransactionRepository.save(savedTx);

            // Generate Invoice
            InvoiceEntity invoice = superAdminBillingService.generateInvoice(savedTx);

            // Finalize Coupon if used
            finalizeCouponIfReserved(session, savedTx.getId(), invoice.getId(), sub.getId());

            // Complete Session
            session.setStatus(CheckoutStatus.COMPLETED);
            session.setPaymentTransactionId(savedTx.getId());
            session.setProviderOrderId(savedTx.getProviderOrderId());
            session.setSubscriptionId(sub.getId());
            session.setCompletedAt(LocalDateTime.now());
            checkoutSessionRepository.save(session);

            sendFulfillmentNotifications(savedTx, invoice, sub);

            return CheckoutPaymentOrderDto.builder()
                    .checkoutReference(session.getCheckoutReference())
                    .paymentTransactionId(savedTx.getId())
                    .transactionNo(savedTx.getTransactionNo())
                    .provider(PaymentProviderType.MANUAL)
                    .providerOrderId(savedTx.getProviderOrderId())
                    .payableAmount(BigDecimal.ZERO)
                    .currency(session.getCurrency())
                    .status(CheckoutStatus.COMPLETED)
                    .zeroPaymentRequired(true)
                    .expiresAt(session.getExpiresAt())
                    .clientNotes("Zero payment required. Subscription fulfilled immediately.")
                    .build();
        }

        // 2. Gateway Provider Flow
        PaymentProviderAdapter adapter = providerRegistry.getAdapter(providerType);

        // Check if an existing transaction is already created for this session
        PaymentTransactionEntity tx;
        if (session.getPaymentTransactionId() != null) {
            tx = paymentTransactionRepository.findById(session.getPaymentTransactionId()).orElse(null);
        } else {
            tx = null;
        }

        if (tx == null) {
            String txNo = "TXN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
            tx = PaymentTransactionEntity.builder()
                    .transactionNo(txNo)
                    .billingAccountId(session.getBillingAccountId())
                    .customerId(session.getCompanyId() != null ? session.getCompanyId() : session.getUserId())
                    .customerType(session.getCompanyId() != null ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER)
                    .customerName(actor.getName())
                    .customerEmail(actor.getEmail())
                    .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                    .planId(session.getPlanId())
                    .amount(session.getPayableAmount())
                    .currency(session.getCurrency())
                    .provider(providerType)
                    .status(TransactionStatus.PENDING)
                    .idempotencyKey(session.getIdempotencyKey())
                    .version(0L)
                    .build();
            tx = paymentTransactionRepository.save(tx);
        }

        PaymentOrderRequest orderReq = PaymentOrderRequest.builder()
                .internalTransactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .billingAccountId(session.getBillingAccountId())
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType())
                .customerName(actor.getName())
                .customerEmail(actor.getEmail())
                .planId(session.getPlanId())
                .planCode(session.getPlanCode())
                .planName(session.getPlanName())
                .amount(session.getPayableAmount())
                .currency(session.getCurrency())
                .description("HirrApp Subscription Checkout: " + session.getCheckoutReference())
                .idempotencyKey(session.getIdempotencyKey())
                .build();

        // Fraud Signals & Risk Evaluation Engine (Module 42)
        if (riskEvaluationService != null) {
            com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest riskReq =
                    com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest.builder()
                            .assessmentType(com.hyrrapp.modules.billing.risk.RiskAssessmentType.CHECKOUT)
                            .subjectType(com.hyrrapp.modules.billing.risk.RiskSubjectType.CHECKOUT_SESSION)
                            .subjectId(session.getCheckoutReference())
                            .paymentTransactionId(tx.getId())
                            .billingAccountId(session.getBillingAccountId())
                            .companyId(session.getCompanyId())
                            .userId(session.getUserId())
                            .amount(session.getPayableAmount())
                            .currency(session.getCurrency())
                            .clientIp(actor.getEmail())
                            .idempotencyKey(session.getIdempotencyKey())
                            .correlationId(session.getCheckoutReference())
                            .build();

            com.hyrrapp.modules.billing.risk.dto.RiskAssessmentResultDto riskResult =
                    riskEvaluationService.evaluateRisk(riskReq);

            if (riskResult.getAppliedDecision() == com.hyrrapp.modules.billing.risk.RiskDecision.BLOCK) {
                log.warn("Checkout payment initiation blocked by Risk Engine: {}", riskResult.getSafeSummary());
                throw new SecurityException("Checkout payment initiation blocked due to high fraud risk evaluation: " + riskResult.getSafeSummary());
            }
        }

        PaymentOrderResult orderResult = adapter.createPaymentOrder(orderReq);

        tx.setProviderOrderId(orderResult.getProviderOrderId());
        tx.setRawResponseJson(orderResult.getRawResponse());
        paymentTransactionRepository.save(tx);

        session.setPaymentTransactionId(tx.getId());
        session.setProviderOrderId(orderResult.getProviderOrderId());
        session.setStatus(CheckoutStatus.PAYMENT_PENDING);
        session.setConfirmedAt(LocalDateTime.now());
        checkoutSessionRepository.save(session);

        logAudit(actor.getEmail(), "INITIATE_CHECKOUT_PAYMENT", "CheckoutSession", session.getId().toString(),
                "Initiated payment order: " + orderResult.getProviderOrderId() + " with provider " + providerType, null);

        return CheckoutPaymentOrderDto.builder()
                .checkoutReference(session.getCheckoutReference())
                .paymentTransactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .provider(providerType)
                .providerOrderId(orderResult.getProviderOrderId())
                .checkoutKeyId(orderResult.getCheckoutKeyId())
                .payableAmount(session.getPayableAmount())
                .currency(session.getCurrency())
                .status(CheckoutStatus.PAYMENT_PENDING)
                .zeroPaymentRequired(false)
                .expiresAt(session.getExpiresAt())
                .clientNotes("Payment order created with " + providerType)
                .build();
    }

    @Override
    @Transactional(noRollbackFor = {
            CheckoutSessionExpiredException.class,
            com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException.class
    })
    public CheckoutCompletionResultDto completeCheckout(String checkoutReference, CompleteCheckoutRequest request, Authentication auth) {
        if (request == null || request.getProviderOrderId() == null) {
            throw new IllegalArgumentException("Provider order ID is required for checkout completion");
        }

        CheckoutSessionEntity session = checkoutSessionRepository.findByCheckoutReferenceForUpdate(checkoutReference)
                .orElseThrow(() -> new IllegalArgumentException("Checkout session not found: " + checkoutReference));
        billingOwnershipGuard.assertCanManageBillingAccount(auth, session.getBillingAccountId());

        // Idempotency: Already completed
        if (session.getStatus() == CheckoutStatus.COMPLETED) {
            log.info("Checkout session {} already completed", checkoutReference);
            SubscriptionEntity sub = session.getSubscriptionId() != null
                    ? subscriptionRepository.findById(session.getSubscriptionId()).orElse(null)
                    : null;
            PaymentTransactionEntity tx = session.getPaymentTransactionId() != null
                    ? paymentTransactionRepository.findById(session.getPaymentTransactionId()).orElse(null)
                    : null;
            return CheckoutCompletionResultDto.builder()
                    .checkoutReference(session.getCheckoutReference())
                    .checkoutStatus(CheckoutStatus.COMPLETED)
                    .verified(true)
                    .subscriptionId(sub != null ? sub.getId() : null)
                    .subscriptionStatus(sub != null ? sub.getStatus() : SubscriptionStatus.ACTIVE)
                    .paymentTransactionId(tx != null ? tx.getId() : null)
                    .transactionNo(tx != null ? tx.getTransactionNo() : null)
                    .providerPaymentId(tx != null ? tx.getProviderPaymentId() : null)
                    .amountPaid(session.getPayableAmount())
                    .currency(session.getCurrency())
                    .completedAt(session.getCompletedAt())
                    .message("Checkout session already completed successfully")
                    .build();
        }

        // Terminal state check: cancelled or expired sessions cannot be completed
        if (session.getStatus() == CheckoutStatus.CANCELLED || session.getStatus() == CheckoutStatus.EXPIRED) {
            throw new IllegalStateException("Cannot complete checkout session in terminal status: " + session.getStatus());
        }

        // Expiration check
        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            session.setStatus(CheckoutStatus.EXPIRED);
            releaseCouponIfReserved(session, "Session expired before payment completion", auth);
            checkoutSessionRepository.save(session);
            throw new CheckoutSessionExpiredException("Checkout session has expired");
        }

        // 1. Delegate to centralized Cryptographic Payment Verification Engine
        com.hyrrapp.modules.billing.security.verification.PaymentVerificationCommand verifyCmd =
                com.hyrrapp.modules.billing.security.verification.PaymentVerificationCommand.builder()
                        .checkoutReference(session.getCheckoutReference())
                        .providerOrderId(request.getProviderOrderId())
                        .providerPaymentId(request.getProviderPaymentId())
                        .providerSignature(request.getProviderSignature())
                        .expectedAmount(session.getPayableAmount())
                        .expectedCurrency(session.getCurrency())
                        .billingAccountId(session.getBillingAccountId())
                        .verifyProviderStatus(request != null && request.isVerifyProviderStatus())
                        .build();

        com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult verifyResult;
        try {
            verifyResult = paymentVerificationService.verifyPayment(verifyCmd, auth);
        } catch (com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException secEx) {
            session.setStatus(CheckoutStatus.FAILED);
            session.setFailureCategory("SECURITY_VERIFICATION_FAILED");
            session.setFailureReason("Cryptographic verification failed: " + secEx.getDiscrepancyReason());
            checkoutSessionRepository.save(session);
            releaseCouponIfReserved(session, "Verification signature failed", auth);
            throw secEx;
        }

        if (!verifyResult.isVerified()) {
            session.setStatus(CheckoutStatus.FAILED);
            session.setFailureCategory("SECURITY_VERIFICATION_FAILED");
            session.setFailureReason("Cryptographic signature verification failed: " + verifyResult.getDiscrepancyReason());
            checkoutSessionRepository.save(session);
            releaseCouponIfReserved(session, "Verification signature failed", auth);
            throw new com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException(
                    verifyResult.getOutcome(), verifyResult.getDiscrepancyReason()
            );
        }

        PaymentTransactionEntity savedTx = paymentTransactionRepository.findByProviderOrderIdForUpdate(request.getProviderOrderId())
                .orElseGet(() -> paymentTransactionRepository.findByProviderOrderId(request.getProviderOrderId())
                        .orElseThrow(() -> new IllegalStateException("Transaction not found for provider order: " + request.getProviderOrderId())));

        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        // SEC-01 & SEC-11 Subscription Activation Guard
        subscriptionActivationGuard.assertCheckoutSessionVerifiedBeforeActivation(session);
        subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(savedTx);

        // Signature Verified -> Fulfill Purchase
        SubscriptionEntity sub = fulfillSubscription(session, savedTx, actor);
        savedTx.setSubscriptionId(sub.getId());
        paymentTransactionRepository.save(savedTx);

        InvoiceEntity invoice = superAdminBillingService.generateInvoice(savedTx);

        finalizeCouponIfReserved(session, savedTx.getId(), invoice.getId(), sub.getId());

        session.setStatus(CheckoutStatus.COMPLETED);
        session.setPaymentTransactionId(savedTx.getId());
        session.setSubscriptionId(sub.getId());
        session.setCompletedAt(LocalDateTime.now());
        CheckoutSessionEntity savedSession = checkoutSessionRepository.save(session);

        sendFulfillmentNotifications(savedTx, invoice, sub);

        logAudit(actor.getEmail(), "CHECKOUT_COMPLETED", "CheckoutSession", savedSession.getId().toString(),
                "Checkout completed successfully, subscription " + sub.getId() + " activated", null);

        return CheckoutCompletionResultDto.builder()
                .checkoutReference(savedSession.getCheckoutReference())
                .checkoutStatus(CheckoutStatus.COMPLETED)
                .verified(true)
                .subscriptionId(sub.getId())
                .subscriptionStatus(sub.getStatus())
                .paymentTransactionId(savedTx.getId())
                .transactionNo(savedTx.getTransactionNo())
                .providerPaymentId(savedTx.getProviderPaymentId())
                .invoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .amountPaid(savedSession.getPayableAmount())
                .currency(savedSession.getCurrency())
                .completedAt(savedSession.getCompletedAt())
                .message("Payment verified and subscription activated successfully")
                .build();
    }

    @Override
    @Transactional
    public CheckoutSessionDto cancelCheckout(String checkoutReference, CancelCheckoutRequest request, Authentication auth) {
        CheckoutSessionEntity session = findSessionByRef(checkoutReference);
        billingOwnershipGuard.assertCanManageBillingAccount(auth, session.getBillingAccountId());

        if (session.getStatus().isTerminal()) {
            throw new IllegalStateException("Cannot cancel checkout session in terminal status: " + session.getStatus());
        }

        String reason = request != null && request.getReason() != null ? request.getReason() : "Customer cancelled checkout";
        session.setStatus(CheckoutStatus.CANCELLED);
        session.setCancelledAt(LocalDateTime.now());
        session.setFailureReason(reason);

        // Cancel linked pending transaction to prevent fraudulent revival
        if (session.getPaymentTransactionId() != null) {
            paymentTransactionRepository.findById(session.getPaymentTransactionId()).ifPresent(tx -> {
                if (tx.getStatus() == TransactionStatus.PENDING) {
                    tx.setStatus(TransactionStatus.CANCELED);
                    tx.setFailureReason(reason);
                    paymentTransactionRepository.save(tx);
                }
            });
        }

        releaseCouponIfReserved(session, reason, auth);

        CheckoutSessionEntity saved = checkoutSessionRepository.save(session);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        logAudit(actor.getEmail(), "CANCEL_CHECKOUT_SESSION", "CheckoutSession", saved.getId().toString(),
                "Cancelled checkout session: " + reason, null);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CheckoutSessionDto retryCheckout(String checkoutReference, Authentication auth) {
        CheckoutSessionEntity session = findSessionByRef(checkoutReference);
        billingOwnershipGuard.assertCanManageBillingAccount(auth, session.getBillingAccountId());

        if (!session.getStatus().canRetry()) {
            throw new IllegalStateException("Checkout session status " + session.getStatus() + " is not eligible for retry");
        }

        CreateCheckoutSessionRequest retryReq = CreateCheckoutSessionRequest.builder()
                .planId(session.getPlanId())
                .planVersionId(session.getPlanVersionId())
                .billingInterval(session.getBillingInterval())
                .billingAccountId(session.getBillingAccountId())
                .operationType(session.getOperationType())
                .subscriptionId(session.getSubscriptionId())
                .couponCode(session.getCouponCode())
                .provider(session.getProvider())
                .notes("Retry of session " + session.getCheckoutReference())
                .build();

        return createCheckoutSession(retryReq, auth);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CheckoutSessionDto> listCustomerCheckouts(Authentication auth, Pageable pageable) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        Optional<BillingAccountEntity> account = billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL);
        if (account.isEmpty()) {
            return Page.empty(pageable);
        }
        return checkoutSessionRepository.findByBillingAccountId(account.get().getId(), pageable)
                .map(this::mapToDto);
    }

    @Override
    @Transactional
    public int processExpiredCheckouts() {
        List<CheckoutStatus> activeStatuses = List.of(CheckoutStatus.CREATED, CheckoutStatus.PRICING_CONFIRMED, CheckoutStatus.PAYMENT_PENDING);
        List<CheckoutSessionEntity> expired = checkoutSessionRepository.findExpiredSessions(activeStatuses, LocalDateTime.now());

        int count = 0;
        for (CheckoutSessionEntity session : expired) {
            session.setStatus(CheckoutStatus.EXPIRED);
            releaseCouponIfReserved(session, "Automated background expiration sweep", null);
            checkoutSessionRepository.save(session);
            count++;
        }

        if (count > 0) {
            log.info("Processed and expired {} checkout sessions", count);
        }
        return count;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CheckoutSessionDto> listAdminCheckouts(CheckoutFilterCriteria criteria, Pageable pageable) {
        // Simple admin pageable retrieval
        if (criteria != null && criteria.getBillingAccountId() != null) {
            return checkoutSessionRepository.findByBillingAccountId(criteria.getBillingAccountId(), pageable)
                    .map(this::mapToDto);
        }
        return checkoutSessionRepository.findAll(pageable).map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutSessionDto getAdminCheckout(Long id) {
        CheckoutSessionEntity session = checkoutSessionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Checkout session not found: " + id));
        return mapToDto(session);
    }

    @Override
    @Transactional
    public CheckoutSessionDto adminExpireCheckout(Long id, String reason, String actorEmail) {
        CheckoutSessionEntity session = checkoutSessionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Checkout session not found: " + id));

        if (session.getStatus().isTerminal()) {
            throw new IllegalStateException("Session is already in terminal state: " + session.getStatus());
        }

        session.setStatus(CheckoutStatus.EXPIRED);
        session.setFailureReason(reason != null ? reason : "Manually expired by admin");
        releaseCouponIfReserved(session, session.getFailureReason(), null);

        CheckoutSessionEntity saved = checkoutSessionRepository.save(session);
        logAudit(actorEmail, "ADMIN_EXPIRE_CHECKOUT", "CheckoutSession", saved.getId().toString(),
                "Manually expired checkout session: " + session.getFailureReason(), null);

        return mapToDto(saved);
    }

    // =========================================================================
    // Internal Helper Methods
    // =========================================================================

    private CheckoutSessionEntity findSessionByRef(String checkoutReference) {
        return checkoutSessionRepository.findByCheckoutReference(checkoutReference)
                .orElseThrow(() -> new IllegalArgumentException("Checkout session not found: " + checkoutReference));
    }

    private com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto calculateTaxQuote(
            Long billingAccountId, String currency, BigDecimal grossAmount, BigDecimal discountAmount) {
        if (taxCalculationService == null) {
            throw new com.hyrrapp.common.exception.ServiceUnavailableException(
                    "Tax calculation service is unavailable; checkout cannot be priced safely");
        }

        var request = com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto.builder()
                .billingAccountId(billingAccountId)
                .currency(currency)
                .grossAmount(grossAmount)
                .discountAmount(discountAmount)
                .contextType("CHECKOUT_QUOTE")
                .build();
        final com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto quote;
        try {
            quote = taxCalculationService.previewTax(request);
        } catch (RuntimeException ex) {
            throw new com.hyrrapp.common.exception.ServiceUnavailableException(
                    "Tax calculation is temporarily unavailable; checkout cannot be priced safely", ex);
        }
        if (quote == null
                || quote.getFinalTotalAmount() == null
                || quote.getTotalTaxAmount() == null
                || quote.getEffectiveTaxRate() == null
                || quote.getCurrency() == null
                || !currency.equalsIgnoreCase(quote.getCurrency())
                || quote.getGrossAmount() == null
                || quote.getGrossAmount().compareTo(grossAmount) != 0
                || quote.getDiscountAmount() == null
                || quote.getDiscountAmount().compareTo(discountAmount) != 0
                || quote.getFinalTotalAmount().signum() < 0
                || quote.getTotalTaxAmount().signum() < 0) {
            throw new com.hyrrapp.common.exception.ServiceUnavailableException(
                    "Tax calculation returned an incomplete or inconsistent checkout quote");
        }
        return quote;
    }

    private SubscriptionEntity fulfillSubscription(CheckoutSessionEntity session, PaymentTransactionEntity tx, User actor) {
        if (session.getOperationType() == CheckoutOperationType.PLAN_CHANGE && session.getSubscriptionId() != null) {
            SubscriptionEntity sub = subscriptionRepository.findById(session.getSubscriptionId())
                    .orElseThrow(() -> new IllegalStateException("Subscription not found: " + session.getSubscriptionId()));
            sub.setPlanId(session.getPlanId());
            sub.setPlanVersionId(session.getPlanVersionId());
            sub.setBillingInterval(session.getBillingInterval());
            sub.setCurrentPrice(session.getBaseAmount());
            sub.setStatus(SubscriptionStatus.ACTIVE);
            sub.setPaymentStatus("PAID");
            SubscriptionEntity savedSub = subscriptionRepository.save(sub);
            if (entitlementProvisioningService != null) {
                try {
                    entitlementProvisioningService.onSubscriptionActivated(savedSub, session.getCheckoutReference());
                } catch (Exception ex) {
                    log.warn("Failed to provision entitlements for session {}: {}", session.getCheckoutReference(), ex.getMessage());
                }
            }
            return savedSub;
        }

        SubscriptionEntity sub = SubscriptionEntity.builder()
                .billingAccountId(session.getBillingAccountId())
                .companyId(session.getCompanyId())
                .userId(session.getUserId())
                .planId(session.getPlanId())
                .planVersionId(session.getPlanVersionId())
                .subscriberType(session.getCompanyId() != null ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(session.getBillingInterval())
                .currentPrice(session.getBaseAmount())
                .currency(session.getCurrency())
                .startDate(LocalDateTime.now())
                .renewalDate(session.getBillingInterval() == BillingInterval.ANNUAL ? LocalDateTime.now().plusYears(1) : LocalDateTime.now().plusMonths(1))
                .nextBillingDate(session.getBillingInterval() == BillingInterval.ANNUAL ? LocalDateTime.now().plusYears(1) : LocalDateTime.now().plusMonths(1))
                .paymentStatus("PAID")
                .autoRenew(true)
                .build();
        SubscriptionEntity savedSub = subscriptionRepository.save(sub);
        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionActivated(savedSub, session.getCheckoutReference());
            } catch (Exception ex) {
                log.warn("Failed to provision entitlements for session {}: {}", session.getCheckoutReference(), ex.getMessage());
            }
        }
        return savedSub;
    }

    private void finalizeCouponIfReserved(CheckoutSessionEntity session, Long transactionId, Long invoiceId, Long subscriptionId) {
        if (session.getCouponCode() != null && !session.getCouponCode().isBlank()) {
            try {
                List<CouponRedemptionEntity> redemptions = couponRedemptionRepository
                        .findByBillingAccountIdOrderByCreatedAtDesc(session.getBillingAccountId());
                for (CouponRedemptionEntity r : redemptions) {
                    if (session.getCouponCode().equalsIgnoreCase(r.getCouponCode())
                            && r.getStatus() == RedemptionStatus.RESERVED) {
                        couponService.finalizeCouponRedemption(r.getRedemptionKey(), transactionId, invoiceId, subscriptionId);
                        break;
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed to finalize coupon redemption for session {}: {}", session.getCheckoutReference(), ex.getMessage());
            }
        }
    }

    private void releaseCouponIfReserved(CheckoutSessionEntity session, String reason, Authentication auth) {
        if (session.getCouponCode() != null && !session.getCouponCode().isBlank()) {
            try {
                List<CouponRedemptionEntity> redemptions = couponRedemptionRepository
                        .findByBillingAccountIdOrderByCreatedAtDesc(session.getBillingAccountId());
                for (CouponRedemptionEntity r : redemptions) {
                    if (session.getCouponCode().equalsIgnoreCase(r.getCouponCode())
                            && r.getStatus() == RedemptionStatus.RESERVED) {
                        couponService.releaseCouponReservation(r.getRedemptionKey(), reason, auth);
                        break;
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed to release coupon reservation for session {}: {}", session.getCheckoutReference(), ex.getMessage());
            }
        }
    }

    private void sendFulfillmentNotifications(PaymentTransactionEntity tx, InvoiceEntity invoice, SubscriptionEntity sub) {
        try {
            billingNotificationService.sendPaymentConfirmationNotification(tx, invoice);
            billingNotificationService.sendInvoiceIssuedNotification(invoice);
            billingNotificationService.sendSubscriptionActivatedNotification(sub);
        } catch (Exception ex) {
            log.warn("Notification dispatch failed for tx {}: {}", tx.getTransactionNo(), ex.getMessage());
        }
    }

    private BillingAccountEntity resolveBillingAccountForActor(User actor, Long requestedAccountId, Authentication auth) {
        if (requestedAccountId != null) {
            return billingOwnershipGuard.assertCanManageBillingAccount(auth, requestedAccountId);
        }
        Optional<BillingAccountEntity> existing = billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL);
        if (existing.isPresent()) {
            return existing.get();
        }
        BillingAccountEntity newAccount = BillingAccountEntity.builder()
                .accountNumber("BA-" + actor.getId() + "-" + System.currentTimeMillis())
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(actor.getId())
                .billingEmail(actor.getEmail())
                .billingName(actor.getName())
                .status(BillingAccountStatus.ACTIVE)
                .version(0L)
                .build();
        return billingAccountRepository.save(newAccount);
    }

    private String serializeSnapshot(CheckoutPricingSnapshot snapshot) {
        try {
            objectMapper.findAndRegisterModules();
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize pricing snapshot to JSON: {}", e.getMessage());
            return null;
        }
    }

    private CheckoutPricingSnapshot deserializeSnapshot(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            objectMapper.findAndRegisterModules();
            return objectMapper.readValue(json, CheckoutPricingSnapshot.class);
        } catch (Exception e) {
            return null;
        }
    }

    private CheckoutSessionDto mapToDto(CheckoutSessionEntity entity) {
        return CheckoutSessionDto.builder()
                .id(entity.getId())
                .checkoutReference(entity.getCheckoutReference())
                .billingAccountId(entity.getBillingAccountId())
                .userId(entity.getUserId())
                .companyId(entity.getCompanyId())
                .operationType(entity.getOperationType())
                .subscriptionId(entity.getSubscriptionId())
                .planId(entity.getPlanId())
                .planVersionId(entity.getPlanVersionId())
                .planCode(entity.getPlanCode())
                .planName(entity.getPlanName())
                .billingInterval(entity.getBillingInterval())
                .status(entity.getStatus())
                .currency(entity.getCurrency())
                .baseAmount(entity.getBaseAmount())
                .discountAmount(entity.getDiscountAmount())
                .prorationAmount(entity.getProrationAmount())
                .taxAmount(entity.getTaxAmount())
                .payableAmount(entity.getPayableAmount())
                .couponCode(entity.getCouponCode())
                .provider(entity.getProvider())
                .providerOrderId(entity.getProviderOrderId())
                .paymentTransactionId(entity.getPaymentTransactionId())
                .expiresAt(entity.getExpiresAt())
                .confirmedAt(entity.getConfirmedAt())
                .completedAt(entity.getCompletedAt())
                .cancelledAt(entity.getCancelledAt())
                .createdAt(entity.getCreatedAt())
                .zeroPaymentRequired(entity.getPayableAmount() != null && entity.getPayableAmount().compareTo(BigDecimal.ZERO) == 0)
                .retryEligible(entity.getStatus() != null && entity.getStatus().canRetry())
                .cancellable(entity.getStatus() != null && entity.getStatus().canCancel())
                .pricingSnapshot(deserializeSnapshot(entity.getPricingSnapshotJson()))
                .build();
    }

    private void logAudit(String actorEmail, String action, String targetEntity, String targetId, String summary, String reason) {
        BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.com")
                .actorRole("USER")
                .action(action)
                .targetEntity(targetEntity)
                .targetEntityId(targetId)
                .safeSummary(summary)
                .reason(reason)
                .build();
        auditLogRepository.save(audit);
    }
}
