package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.CouponService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
public class PaymentOrchestrationServiceImpl implements PaymentOrchestrationService {

    private final PaymentProviderRegistry providerRegistry;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final PricingEngineService pricingEngineService;
    private final CouponService couponService;
    private final BillingNotificationService billingNotificationService;
    private final SuperAdminBillingService superAdminBillingService;
    private final BillingAuditLogRepository auditLogRepository;
    private final com.hyrrapp.modules.billing.security.verification.PaymentVerificationService paymentVerificationService;
    private final com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard subscriptionActivationGuard;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.risk.RiskEvaluationService riskEvaluationService;

    public void setEntitlementProvisioningService(com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService) {
        this.entitlementProvisioningService = entitlementProvisioningService;
    }

    public void setRiskEvaluationService(com.hyrrapp.modules.billing.risk.RiskEvaluationService riskEvaluationService) {
        this.riskEvaluationService = riskEvaluationService;
    }

    public PaymentOrchestrationServiceImpl(
            PaymentProviderRegistry providerRegistry,
            PaymentTransactionRepository paymentTransactionRepository,
            SubscriptionPlanRepository planRepository,
            SubscriptionRepository subscriptionRepository,
            BillingAccountRepository billingAccountRepository,
            BillingOwnershipGuard billingOwnershipGuard,
            PricingEngineService pricingEngineService,
            CouponService couponService,
            BillingNotificationService billingNotificationService,
            SuperAdminBillingService superAdminBillingService,
            BillingAuditLogRepository auditLogRepository
    ) {
        this(providerRegistry, paymentTransactionRepository, planRepository, subscriptionRepository,
                billingAccountRepository, billingOwnershipGuard, pricingEngineService, couponService,
                billingNotificationService, superAdminBillingService, auditLogRepository, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public PaymentOrchestrationServiceImpl(
            PaymentProviderRegistry providerRegistry,
            PaymentTransactionRepository paymentTransactionRepository,
            SubscriptionPlanRepository planRepository,
            SubscriptionRepository subscriptionRepository,
            BillingAccountRepository billingAccountRepository,
            BillingOwnershipGuard billingOwnershipGuard,
            PricingEngineService pricingEngineService,
            CouponService couponService,
            BillingNotificationService billingNotificationService,
            SuperAdminBillingService superAdminBillingService,
            BillingAuditLogRepository auditLogRepository,
            com.hyrrapp.modules.billing.security.verification.PaymentVerificationService paymentVerificationService,
            com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard subscriptionActivationGuard
    ) {
        this.providerRegistry = providerRegistry;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.billingAccountRepository = billingAccountRepository;
        this.billingOwnershipGuard = billingOwnershipGuard;
        this.pricingEngineService = pricingEngineService;
        this.couponService = couponService;
        this.billingNotificationService = billingNotificationService;
        this.superAdminBillingService = superAdminBillingService;
        this.auditLogRepository = auditLogRepository;
        this.paymentVerificationService = paymentVerificationService != null
                ? paymentVerificationService
                : new com.hyrrapp.modules.billing.security.verification.PaymentVerificationServiceImpl(
                        paymentTransactionRepository, null, providerRegistry, billingOwnershipGuard,
                        new com.hyrrapp.modules.billing.service.RazorpayHelperService(), auditLogRepository);
        this.subscriptionActivationGuard = subscriptionActivationGuard != null
                ? subscriptionActivationGuard
                : new com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard();
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService;

    public void setIdempotencyService(com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @Override
    @Transactional
    public CheckoutOrderResponse createCheckoutOrder(CheckoutOrderRequest request, Authentication auth) {
        if (request == null || request.getPlanId() == null) {
            throw new IllegalArgumentException("Plan ID must not be null");
        }

        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        // 1. Resolve or create multi-tenant BillingAccountEntity
        BillingAccountEntity account = resolveBillingAccountForActor(actor, request.getBillingAccountId(), request.getCompanyId(), auth);

        // 2. Resolve Plan and Authoritative Pricing
        SubscriptionPlanEntity plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription plan not found: " + request.getPlanId()));

        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : BillingInterval.MONTHLY;
        PlanPriceSnapshot priceSnapshot = pricingEngineService.resolvePrice(plan.getId(), LocalDateTime.now(), plan.getCurrency(), interval);

        BigDecimal basePrice = priceSnapshot.getAmount();
        BigDecimal baseAmount = basePrice;
        if (interval == BillingInterval.ANNUAL) {
            // Apply annual calculation (12 months with 20% standard discount or as configured)
            baseAmount = basePrice.multiply(BigDecimal.valueOf(12)).multiply(new BigDecimal("0.80")).setScale(2, RoundingMode.HALF_UP);
        }

        // 3. Apply Coupon Discount if provided
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal finalAmount = baseAmount;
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
                finalAmount = valRes.getFinalAmount();
                couponCode = valRes.getCouponCode();

                // Reserve the coupon for this checkout flow
                couponService.reserveCoupon(ReserveCouponRequest.builder()
                        .couponCode(couponCode)
                        .planId(plan.getId())
                        .purchaseAmount(baseAmount)
                        .billingInterval(interval)
                        .currency(plan.getCurrency())
                        .idempotencyKey(request.getIdempotencyKey())
                        .build(), auth);
            } else {
                log.warn("Coupon {} validation failed: {}", request.getCouponCode(), valRes.getRejectionReason());
            }
        }

        // 4. Idempotency Check & Fingerprint Validation
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            if (idempotencyService != null) {
                String scope = "ACCOUNT:" + account.getId();
                final BigDecimal currentBaseAmount = baseAmount;
                final BigDecimal currentDiscountAmount = discountAmount;
                final BigDecimal currentFinalAmount = finalAmount;
                final String currentCouponCode = couponCode;
                return idempotencyService.execute(
                        request.getIdempotencyKey(),
                        scope,
                        account.getId(),
                        com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType.PAYMENT_EXECUTE,
                        request,
                        CheckoutOrderResponse.class,
                        () -> doCreateCheckoutOrder(request, actor, account, plan, interval, currentBaseAmount, currentDiscountAmount, currentFinalAmount, currentCouponCode, auth)
                );
            } else {
                Optional<PaymentTransactionEntity> existing = paymentTransactionRepository
                        .findByIdempotencyKeyAndBillingAccountId(request.getIdempotencyKey(), account.getId());
                if (existing.isPresent()) {
                    PaymentTransactionEntity tx = existing.get();
                    if (tx.getStatus() == TransactionStatus.PENDING || tx.getStatus() == TransactionStatus.SUCCEEDED) {
                        log.info("Idempotent checkout hit: returning existing transaction {}", tx.getTransactionNo());
                        return buildCheckoutResponse(tx, plan, interval, discountAmount, baseAmount, couponCode);
                    }
                }
            }
        }

        return doCreateCheckoutOrder(request, actor, account, plan, interval, baseAmount, discountAmount, finalAmount, couponCode, auth);
    }

    private CheckoutOrderResponse doCreateCheckoutOrder(
            CheckoutOrderRequest request,
            User actor,
            BillingAccountEntity account,
            SubscriptionPlanEntity plan,
            BillingInterval interval,
            BigDecimal baseAmount,
            BigDecimal discountAmount,
            BigDecimal finalAmount,
            String couponCode,
            Authentication auth
    ) {
        // 5. Provider Resolution
        PaymentProviderType providerType = request.getProvider() != null
                ? request.getProvider()
                : providerRegistry.getDefaultAdapter().getProviderType();
        PaymentProviderAdapter adapter = providerRegistry.getAdapter(providerType);

        // 6. Zero-amount handling (e.g. 100% coupon)
        boolean zeroPayment = finalAmount.compareTo(BigDecimal.ZERO) == 0;
        String txNo = "TXN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .transactionNo(txNo)
                .billingAccountId(account.getId())
                .customerId(account.getAccountType() == BillingAccountType.COMPANY ? account.getCompanyId() : account.getUserId())
                .customerType(account.getAccountType() == BillingAccountType.COMPANY ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER)
                .customerName(actor.getName())
                .customerEmail(actor.getEmail())
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .planId(plan.getId())
                .amount(finalAmount)
                .currency(plan.getCurrency())
                .provider(providerType)
                .status(zeroPayment ? TransactionStatus.SUCCEEDED : TransactionStatus.PENDING)
                .idempotencyKey(request.getIdempotencyKey())
                .version(0L)
                .build();

        if (zeroPayment) {
            tx.setProviderOrderId("zero_order_" + UUID.randomUUID().toString().substring(0, 12));
            tx.setVerificationOutcome(com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome.ZERO_COST_VERIFIED.name());
            tx.setVerificationMethod("ZERO_COST_COUPON");
            tx.setVerifiedAt(LocalDateTime.now());
            tx.setVerifiedBy(actor.getEmail());
            tx = paymentTransactionRepository.save(tx);
            logAudit(actor.getEmail(), "ZERO_COST_CHECKOUT", "PaymentTransaction", tx.getId().toString(),
                    "100% discount applied. Bypassed provider gateway.", null);
            return buildCheckoutResponse(tx, plan, interval, discountAmount, baseAmount, couponCode);
        }

        tx = paymentTransactionRepository.save(tx);

        // 6.5 Fraud Signals & Risk Evaluation Engine (Module 42)
        if (riskEvaluationService != null) {
            com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest riskReq =
                    com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest.builder()
                            .assessmentType(com.hyrrapp.modules.billing.risk.RiskAssessmentType.CHECKOUT)
                            .subjectType(com.hyrrapp.modules.billing.risk.RiskSubjectType.BILLING_ACCOUNT)
                            .subjectId(String.valueOf(account.getId()))
                            .paymentTransactionId(tx.getId())
                            .billingAccountId(account.getId())
                            .companyId(account.getCompanyId())
                            .userId(account.getUserId())
                            .amount(finalAmount)
                            .currency(plan.getCurrency())
                            .clientIp(actor.getEmail())
                            .idempotencyKey(request.getIdempotencyKey())
                            .correlationId(txNo)
                            .build();

            com.hyrrapp.modules.billing.risk.dto.RiskAssessmentResultDto riskResult =
                    riskEvaluationService.evaluateRisk(riskReq);

            if (riskResult.getAppliedDecision() == com.hyrrapp.modules.billing.risk.RiskDecision.BLOCK) {
                log.warn("Payment initiation blocked by Risk Engine: {}", riskResult.getSafeSummary());
                throw new SecurityException("Payment initiation blocked due to high fraud risk evaluation: " + riskResult.getSafeSummary());
            }
        }

        // 7. Call Provider Adapter
        PaymentOrderRequest orderReq = PaymentOrderRequest.builder()
                .internalTransactionId(tx.getId())
                .transactionNo(txNo)
                .billingAccountId(account.getId())
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType())
                .customerName(actor.getName())
                .customerEmail(actor.getEmail())
                .planId(plan.getId())
                .planCode(plan.getCode())
                .planName(plan.getName())
                .amount(finalAmount)
                .currency(plan.getCurrency())
                .description("HirrApp Subscription - " + plan.getName())
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        PaymentOrderResult orderResult = adapter.createPaymentOrder(orderReq);
        tx.setProviderOrderId(orderResult.getProviderOrderId());
        tx.setRawResponseJson(orderResult.getRawResponse());
        tx = paymentTransactionRepository.save(tx);

        logAudit(actor.getEmail(), "CREATE_CHECKOUT_ORDER", "PaymentTransaction", tx.getId().toString(),
                "Created payment order: " + orderResult.getProviderOrderId() + " with provider " + providerType, null);

        CheckoutOrderResponse response = buildCheckoutResponse(tx, plan, interval, discountAmount, baseAmount, couponCode);
        response.setCheckoutKeyId(orderResult.getCheckoutKeyId());
        return response;
    }

    @Override
    @Transactional
    public PaymentVerificationResponse verifyAndActivatePayment(PaymentVerificationRequest request, Authentication auth) {
        if (request == null || request.getProviderOrderId() == null) {
            throw new IllegalArgumentException("Provider order ID is required for verification");
        }

        String idemKey = request.getIdempotencyKey();
        if (idemKey == null || idemKey.isBlank()) {
            idemKey = "VERIFY_ORDER:" + request.getProviderOrderId().trim();
        }

        if (idempotencyService != null) {
            String scope = "ORDER:" + request.getProviderOrderId().trim();
            return idempotencyService.execute(
                    idemKey,
                    scope,
                    null,
                    com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType.PAYMENT_EXECUTE,
                    request,
                    PaymentVerificationResponse.class,
                    () -> doVerifyAndActivatePayment(request, auth)
            );
        }

        return doVerifyAndActivatePayment(request, auth);
    }

    private PaymentVerificationResponse doVerifyAndActivatePayment(PaymentVerificationRequest request, Authentication auth) {
        // 1. Delegate to centralized Cryptographic Payment Verification Engine
        com.hyrrapp.modules.billing.security.verification.PaymentVerificationCommand verifyCmd =
                com.hyrrapp.modules.billing.security.verification.PaymentVerificationCommand.builder()
                        .providerOrderId(request.getProviderOrderId())
                        .providerPaymentId(request.getProviderPaymentId())
                        .providerSignature(request.getProviderSignature())
                        .idempotencyKey(request.getIdempotencyKey())
                        .verifyProviderStatus(request.isVerifyProviderStatus())
                        .build();

        com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult verifyResult =
                paymentVerificationService.verifyPayment(verifyCmd, auth);

        if (!verifyResult.isVerified()) {
            throw new com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException(
                    verifyResult.getOutcome(), verifyResult.getDiscrepancyReason()
            );
        }

        PaymentTransactionEntity savedTx = paymentTransactionRepository.findByProviderOrderIdForUpdate(request.getProviderOrderId())
                .orElseGet(() -> paymentTransactionRepository.findByProviderOrderId(request.getProviderOrderId())
                        .orElseThrow(() -> new IllegalStateException("Transaction not found after verification: " + request.getProviderOrderId())));

        // Idempotency: If subscription is already linked, return existing response
        if (savedTx.getSubscriptionId() != null) {
            SubscriptionEntity existingSub = subscriptionRepository.findById(savedTx.getSubscriptionId()).orElse(null);
            return PaymentVerificationResponse.builder()
                    .verified(true)
                    .transactionNo(savedTx.getTransactionNo())
                    .providerPaymentId(savedTx.getProviderPaymentId())
                    .status(savedTx.getStatus())
                    .subscriptionId(existingSub != null ? existingSub.getId() : null)
                    .subscriptionStatus(existingSub != null ? existingSub.getStatus() : SubscriptionStatus.ACTIVE)
                    .message("Payment already verified successfully")
                    .build();
        }

        // SEC-01 & SEC-11 Centralized Fail-Closed Subscription Activation Guard
        subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(savedTx);

        // 6. Activate Subscription
        SubscriptionPlanEntity plan = planRepository.findById(savedTx.getPlanId())
                .orElseThrow(() -> new IllegalStateException("Plan not found: " + savedTx.getPlanId()));

        SubscriptionEntity sub = SubscriptionEntity.builder()
                .billingAccountId(savedTx.getBillingAccountId())
                .companyId(savedTx.getCustomerType() == PlanAudience.COMPANY ? savedTx.getCustomerId() : null)
                .userId(savedTx.getCustomerType() == PlanAudience.INDIVIDUAL_USER ? savedTx.getCustomerId() : null)
                .planId(plan.getId())
                .subscriberType(savedTx.getCustomerType())
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(savedTx.getAmount())
                .currency(savedTx.getCurrency())
                .startDate(LocalDateTime.now())
                .renewalDate(LocalDateTime.now().plusMonths(1))
                .nextBillingDate(LocalDateTime.now().plusMonths(1))
                .paymentStatus("PAID")
                .autoRenew(true)
                .build();
        SubscriptionEntity savedSub = subscriptionRepository.save(sub);

        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionActivated(savedSub, "TXN-" + savedTx.getId());
            } catch (Exception ex) {
                log.warn("Failed to provision entitlements for tx {}: {}", savedTx.getId(), ex.getMessage());
            }
        }

        savedTx.setSubscriptionId(savedSub.getId());
        paymentTransactionRepository.save(savedTx);

        // 7. Generate Invoice
        InvoiceEntity invoice = superAdminBillingService.generateInvoice(savedTx);

        // 8. Notifications
        try {
            billingNotificationService.sendPaymentConfirmationNotification(savedTx, invoice);
            billingNotificationService.sendInvoiceIssuedNotification(invoice);
            billingNotificationService.sendSubscriptionActivatedNotification(savedSub);
        } catch (Exception ex) {
            log.warn("Failed to dispatch payment notification: {}", ex.getMessage());
        }

        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        String actorEmail = actor != null ? actor.getEmail() : savedTx.getCustomerEmail();
        logAudit(actorEmail, "VERIFY_PAYMENT_SUCCESS", "PaymentTransaction", savedTx.getId().toString(),
                "Verified payment and activated subscription " + savedSub.getId(), null);

        return PaymentVerificationResponse.builder()
                .verified(true)
                .transactionNo(savedTx.getTransactionNo())
                .providerPaymentId(savedTx.getProviderPaymentId())
                .status(savedTx.getStatus())
                .subscriptionId(savedSub.getId())
                .subscriptionStatus(savedSub.getStatus())
                .invoiceId(invoice.getId())
                .invoiceNo(invoice.getInvoiceNumber())
                .message("Payment verified and subscription activated successfully")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerPaymentStatusDto getCustomerPaymentStatus(Long transactionId, Authentication auth) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Payment transaction not found: " + transactionId));

        billingOwnershipGuard.assertCanAccessTransaction(auth, tx);

        boolean subActive = false;
        if (tx.getSubscriptionId() != null) {
            subActive = subscriptionRepository.findById(tx.getSubscriptionId())
                    .map(s -> s.getStatus() == SubscriptionStatus.ACTIVE)
                    .orElse(false);
        }

        return CustomerPaymentStatusDto.builder()
                .transactionNo(tx.getTransactionNo())
                .transactionId(tx.getId())
                .billingAccountId(tx.getBillingAccountId())
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .provider(tx.getProvider())
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .status(tx.getStatus())
                .normalizedStatus(PaymentNormalizedStatus.fromTransactionStatus(tx.getStatus()))
                .createdAt(tx.getCreatedAt())
                .failureReason(tx.getFailureReason())
                .subscriptionId(tx.getSubscriptionId())
                .subscriptionActive(subActive)
                .retryEligible(tx.getStatus() == TransactionStatus.FAILED || tx.getStatus() == TransactionStatus.CANCELED)
                .build();
    }

    @Override
    @Transactional
    public CheckoutOrderResponse retryCheckout(Long transactionId, Authentication auth) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));

        billingOwnershipGuard.assertCanAccessTransaction(auth, tx);

        if (tx.getStatus() == TransactionStatus.SUCCEEDED) {
            throw new IllegalStateException("Cannot retry a transaction that has already succeeded");
        }

        CheckoutOrderRequest retryReq = CheckoutOrderRequest.builder()
                .planId(tx.getPlanId())
                .billingInterval(BillingInterval.MONTHLY)
                .billingAccountId(tx.getBillingAccountId())
                .provider(tx.getProvider())
                .build();

        return createCheckoutOrder(retryReq, auth);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentProviderConfig> getAdminProviderConfigs() {
        return providerRegistry.getSafeProviderConfigurations();
    }

    @Override
    public ProviderHealthResult checkProviderHealth(PaymentProviderType provider) {
        PaymentProviderAdapter adapter = providerRegistry.getAdapter(provider);
        return adapter.checkHealth();
    }

    @Override
    @Transactional
    public void setProviderEnabled(PaymentProviderType provider, boolean enabled, String actorEmail) {
        PaymentProviderAdapter adapter = providerRegistry.getAdapter(provider);
        adapter.setEnabled(enabled);
        logAudit(actorEmail, "SET_PROVIDER_STATUS", "PaymentProvider", provider.name(),
                "Set provider " + provider + " enabled state to " + enabled, null);
    }

    @Override
    @Transactional
    public void setDefaultProvider(PaymentProviderType provider, String actorEmail) {
        providerRegistry.setDefaultProvider(provider);
        logAudit(actorEmail, "SET_DEFAULT_PROVIDER", "PaymentProvider", provider.name(),
                "Set default payment provider to " + provider, null);
    }

    @Override
    @Transactional
    public PaymentStatusResult refreshTransactionStatus(Long transactionId, String actorEmail) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));

        PaymentProviderAdapter adapter = providerRegistry.getAdapter(tx.getProvider());
        PaymentStatusResult statusResult = adapter.getPaymentStatus(tx.getProviderOrderId(), tx.getProviderPaymentId());

        tx.setLastStatusCheckAt(LocalDateTime.now());
        if (statusResult.getStatus() == PaymentNormalizedStatus.SUCCEEDED && tx.getStatus() != TransactionStatus.SUCCEEDED) {
            tx.setStatus(TransactionStatus.SUCCEEDED);
        } else if (statusResult.getStatus() == PaymentNormalizedStatus.FAILED && tx.getStatus() != TransactionStatus.FAILED) {
            tx.setStatus(TransactionStatus.FAILED);
            tx.setFailureReason(statusResult.getFailureReason());
        }
        paymentTransactionRepository.save(tx);

        logAudit(actorEmail, "REFRESH_TRANSACTION_STATUS", "PaymentTransaction", tx.getId().toString(),
                "Refreshed status from provider: " + statusResult.getStatus(), null);

        return statusResult;
    }

    private BillingAccountEntity resolveBillingAccountForActor(User actor, Long requestedAccountId, Long companyId, Authentication auth) {
        if (requestedAccountId != null) {
            return billingOwnershipGuard.assertCanManageBillingAccount(auth, requestedAccountId);
        }

        if (companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            return billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                    .orElseGet(() -> billingAccountRepository.save(BillingAccountEntity.builder()
                            .accountNumber("BA-COMP-" + companyId + "-" + System.currentTimeMillis())
                            .accountType(BillingAccountType.COMPANY)
                            .companyId(companyId)
                            .userId(actor.getId())
                            .billingEmail(actor.getEmail())
                            .billingName(actor.getName())
                            .status(BillingAccountStatus.ACTIVE)
                            .version(0L)
                            .build()));
        }

        // Find existing individual or company billing account
        Optional<BillingAccountEntity> existing = billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL);
        if (existing.isPresent()) {
            return existing.get();
        }

        // Provision individual billing account on-demand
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

    private CheckoutOrderResponse buildCheckoutResponse(PaymentTransactionEntity tx, SubscriptionPlanEntity plan,
                                                         BillingInterval interval, BigDecimal discountAmount,
                                                         BigDecimal baseAmount, String couponCode) {
        return CheckoutOrderResponse.builder()
                .transactionNo(tx.getTransactionNo())
                .internalTransactionId(tx.getId())
                .provider(tx.getProvider())
                .providerOrderId(tx.getProviderOrderId())
                .amount(baseAmount)
                .discountAmount(discountAmount)
                .finalAmount(tx.getAmount())
                .currency(tx.getCurrency())
                .planId(plan.getId())
                .planName(plan.getName())
                .billingInterval(interval)
                .status(PaymentNormalizedStatus.fromTransaction(tx))
                .couponCode(couponCode)
                .zeroPaymentRequired(tx.getAmount().compareTo(BigDecimal.ZERO) == 0)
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
