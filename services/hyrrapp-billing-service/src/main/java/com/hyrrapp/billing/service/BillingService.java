package com.hyrrapp.billing.service;

import com.hyrrapp.billing.dto.CheckoutRequest;
import com.hyrrapp.billing.dto.EntitlementResponse;
import com.hyrrapp.billing.dto.PaymentWebhookRequest;
import com.hyrrapp.billing.entity.BillingInvoice;
import com.hyrrapp.billing.entity.CompanySubscription;
import com.hyrrapp.billing.entity.PaymentRecord;
import com.hyrrapp.billing.entity.SubscriptionPlan;
import com.hyrrapp.billing.repository.BillingInvoiceRepository;
import com.hyrrapp.billing.repository.CompanySubscriptionRepository;
import com.hyrrapp.billing.repository.PaymentRecordRepository;
import com.hyrrapp.billing.repository.SubscriptionPlanRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private final SubscriptionPlanRepository planRepository;
    private final CompanySubscriptionRepository subscriptionRepository;
    private final BillingInvoiceRepository invoiceRepository;
    private final PaymentRecordRepository paymentRepository;

    @PostConstruct
    public void initPlans() {
        // Enforce mandatory commercial pricing invariants: Free=₹1, Premium=₹5, Pro=₹15
        ensurePlan("FREE", "Free Starter", 1, "MONTHLY", 3, false, false);
        ensurePlan("PREMIUM", "Premium Business", 5, "MONTHLY", 15, true, true);
        ensurePlan("PRO", "Enterprise Pro", 15, "MONTHLY", 100, true, true);
    }

    private void ensurePlan(String code, String name, int price, String cycle, int limit, boolean featured, boolean ai) {
        if (planRepository.findByPlanCode(code).isEmpty()) {
            SubscriptionPlan plan = SubscriptionPlan.builder()
                    .planCode(code)
                    .name(name)
                    .priceInr(price)
                    .billingCycle(cycle)
                    .jobPostingLimit(limit)
                    .featuredAllowed(featured)
                    .aiMatchingAllowed(ai)
                    .build();
            planRepository.save(plan);
        }
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlan> getAllPlans() {
        return planRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<SubscriptionPlan> getPlan(String planCode) {
        return planRepository.findByPlanCode(planCode.toUpperCase());
    }

    @Transactional
    public CompanySubscription checkout(CheckoutRequest request) {
        String planCode = request.getPlanCode().toUpperCase();
        SubscriptionPlan plan = planRepository.findByPlanCode(planCode)
                .orElseThrow(() -> new IllegalArgumentException("Unknown plan code: " + planCode));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime end = now.plusMonths(1);

        CompanySubscription sub = CompanySubscription.builder()
                .companyId(request.getCompanyId())
                .planCode(plan.getPlanCode())
                .status(CompanySubscription.Status.ACTIVE)
                .currentPeriodStart(now)
                .currentPeriodEnd(end)
                .build();

        CompanySubscription saved = subscriptionRepository.save(sub);

        // Generate invoice
        String invoiceNum = "INV-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        BillingInvoice invoice = BillingInvoice.builder()
                .invoiceNumber(invoiceNum)
                .companyId(request.getCompanyId())
                .amountInr(plan.getPriceInr())
                .status(BillingInvoice.Status.PAID)
                .paidAt(now)
                .receiptUrl("https://billing.hyrrapp.com/receipts/" + invoiceNum)
                .build();
        invoiceRepository.save(invoice);

        return saved;
    }

    @Transactional
    public PaymentRecord processPaymentWebhook(PaymentWebhookRequest request) {
        // Idempotency check: If key already exists, return existing record without duplicate write
        Optional<PaymentRecord> existing = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            log.info("Idempotent replay detected for key: {}", request.getIdempotencyKey());
            return existing.get();
        }

        PaymentRecord record = PaymentRecord.builder()
                .transactionId(request.getTransactionId())
                .companyId(request.getCompanyId())
                .amountInr(request.getAmountInr())
                .gatewayProvider(request.getGatewayProvider())
                .status(PaymentRecord.Status.SUCCESS)
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        PaymentRecord saved = paymentRepository.save(record);

        // Activate or update subscription
        checkout(CheckoutRequest.builder()
                .companyId(request.getCompanyId())
                .planCode(request.getPlanCode())
                .build());

        return saved;
    }

    @Transactional(readOnly = true)
    public EntitlementResponse getEntitlements(Long companyId) {
        Optional<CompanySubscription> sub = subscriptionRepository
                .findTopByCompanyIdAndStatusOrderByCurrentPeriodEndDesc(companyId, CompanySubscription.Status.ACTIVE);

        if (sub.isPresent() && sub.get().getCurrentPeriodEnd().isAfter(LocalDateTime.now())) {
            SubscriptionPlan plan = planRepository.findByPlanCode(sub.get().getPlanCode())
                    .orElse(null);

            if (plan != null) {
                return EntitlementResponse.builder()
                        .companyId(companyId)
                        .activePlan(plan.getPlanCode())
                        .jobPostingLimit(plan.getJobPostingLimit())
                        .featuredAllowed(plan.isFeaturedAllowed())
                        .aiMatchingAllowed(plan.isAiMatchingAllowed())
                        .subscriptionActive(true)
                        .build();
            }
        }

        // Default Free Starter fallback
        return EntitlementResponse.builder()
                .companyId(companyId)
                .activePlan("FREE")
                .jobPostingLimit(3)
                .featuredAllowed(false)
                .aiMatchingAllowed(false)
                .subscriptionActive(true)
                .build();
    }

    @Transactional(readOnly = true)
    public Optional<CompanySubscription> getActiveSubscription(Long companyId) {
        return subscriptionRepository.findTopByCompanyIdAndStatusOrderByCurrentPeriodEndDesc(
                companyId, CompanySubscription.Status.ACTIVE);
    }
}
