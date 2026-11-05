package com.hyrrapp.billing.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.util.StringUtils;
import java.nio.charset.StandardCharsets;

import com.hyrrapp.billing.dto.*;
import com.hyrrapp.billing.entity.BillingInvoice;
import com.hyrrapp.billing.entity.CompanySubscription;
import com.hyrrapp.billing.entity.PaymentRecord;
import com.hyrrapp.billing.entity.SubscriptionLifecycleHistory;
import com.hyrrapp.billing.entity.SubscriptionPlan;
import com.hyrrapp.billing.gateway.BillingProviderGateway;
import com.hyrrapp.billing.gateway.ProviderCheckoutRequest;
import com.hyrrapp.billing.gateway.ProviderCheckoutResponse;
import com.hyrrapp.billing.repository.BillingInvoiceRepository;
import com.hyrrapp.billing.repository.CompanySubscriptionRepository;
import com.hyrrapp.billing.repository.PaymentRecordRepository;
import com.hyrrapp.billing.repository.SubscriptionLifecycleHistoryRepository;
import com.hyrrapp.billing.repository.SubscriptionPlanRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private final SubscriptionPlanRepository planRepository;
    private final CompanySubscriptionRepository subscriptionRepository;
    private final BillingInvoiceRepository invoiceRepository;
    private final PaymentRecordRepository paymentRepository;
    private final SubscriptionLifecycleHistoryRepository historyRepository;
    private final SubscriptionStateMachine stateMachine;
    private final BillingProviderGateway providerGateway;
    private final BillingEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @PostConstruct
    public void initPlans() {
        // Enforce mandatory commercial pricing invariants: Free=₹1, Premium=₹5, Pro=₹15
        ensurePlan("FREE", "Free Starter", 1, "MONTHLY", 3, false, false, 0);
        ensurePlan("PREMIUM", "Premium Business", 5, "MONTHLY", 15, true, true, 14);
        ensurePlan("PRO", "Enterprise Pro", 15, "MONTHLY", 100, true, true, 14);
    }

    private void ensurePlan(String code, String name, int price, String cycle, int limit, boolean featured, boolean ai, int trialDays) {
        Optional<SubscriptionPlan> existing = planRepository.findByPlanCode(code);
        if (existing.isEmpty()) {
            SubscriptionPlan plan = SubscriptionPlan.builder()
                    .planCode(code)
                    .name(name)
                    .priceInr(price)
                    .billingCycle(cycle)
                    .jobPostingLimit(limit)
                    .featuredAllowed(featured)
                    .aiMatchingAllowed(ai)
                    .version(1)
                    .active(true)
                    .trialDays(trialDays)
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

        // Initiate provider session abstraction
        ProviderCheckoutResponse providerResp = providerGateway.createCheckoutSession(ProviderCheckoutRequest.builder()
                .companyId(request.getCompanyId())
                .planCode(plan.getPlanCode())
                .amountInr(plan.getPriceInr())
                .billingCycle(plan.getBillingCycle())
                .currency("INR")
                .build());

        CompanySubscription sub = CompanySubscription.builder()
                .companyId(request.getCompanyId())
                .planCode(plan.getPlanCode())
                .planVersion(plan.getVersion())
                .status(CompanySubscription.Status.ACTIVE)
                .currentPeriodStart(now)
                .currentPeriodEnd(end)
                .billingProvider(providerResp.getProviderName())
                .providerCustomerId(providerResp.getProviderCustomerId())
                .providerSubscriptionId(providerResp.getProviderSubscriptionId())
                .autoRenew(true)
                .build();

        CompanySubscription saved = subscriptionRepository.save(sub);

        // Record Lifecycle History Audit Trail
        recordHistory(saved.getId(), saved.getCompanyId(), null, CompanySubscription.Status.ACTIVE,
                "Initial checkout and subscription activation", "SYSTEM", UUID.randomUUID().toString());

        // Publish Lifecycle Outbox Events
        SubscriptionLifecycleEventPayload payload = toPayload(saved, null, "Initial checkout");
        eventPublisher.publishSubscriptionEvent("subscription.created", payload, null);
        eventPublisher.publishSubscriptionEvent("subscription.activated", payload, null);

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
    public CompanySubscription cancelSubscription(Long companyId, boolean immediate, String reason, String actor) {
        CompanySubscription sub = getAuthoritativeSubscription(companyId)
                .orElseThrow(() -> new IllegalArgumentException("No active or pending subscription found for company: " + companyId));

        CompanySubscription.Status currentStatus = sub.getStatus();
        CompanySubscription.Status targetStatus = immediate
                ? CompanySubscription.Status.CANCELLED
                : CompanySubscription.Status.CANCEL_SCHEDULED;

        stateMachine.validateTransition(currentStatus, targetStatus);

        LocalDateTime now = LocalDateTime.now();
        sub.setStatus(targetStatus);
        sub.setCancelRequestedAt(now);
        sub.setCancellationReason(reason != null ? reason : "Customer cancellation request");
        sub.setAutoRenew(false);

        if (immediate) {
            sub.setCancelEffectiveAt(now);
        } else {
            sub.setCancelEffectiveAt(sub.getCurrentPeriodEnd());
        }

        if (sub.getProviderSubscriptionId() != null) {
            try {
                providerGateway.cancelSubscription(sub.getProviderSubscriptionId(), !immediate);
            } catch (Exception e) {
                log.warn("Provider gateway cancellation warning for sub {}: {}", sub.getProviderSubscriptionId(), e.getMessage());
            }
        }

        CompanySubscription saved = subscriptionRepository.save(sub);

        recordHistory(saved.getId(), saved.getCompanyId(), currentStatus, targetStatus,
                reason, actor != null ? actor : "USER", UUID.randomUUID().toString());

        String eventType = immediate ? "subscription.cancelled" : "subscription.cancellation-scheduled";
        eventPublisher.publishSubscriptionEvent(eventType, toPayload(saved, currentStatus.name(), reason), null);

        return saved;
    }

    @Transactional
    public CompanySubscription reverseCancellation(Long companyId, String actor) {
        CompanySubscription sub = getAuthoritativeSubscription(companyId)
                .orElseThrow(() -> new IllegalArgumentException("No subscription found for company: " + companyId));

        if (sub.getStatus() != CompanySubscription.Status.CANCEL_SCHEDULED) {
            throw new IllegalStateException("Cannot reverse cancellation when subscription status is " + sub.getStatus());
        }

        CompanySubscription.Status currentStatus = sub.getStatus();
        CompanySubscription.Status targetStatus = CompanySubscription.Status.ACTIVE;

        stateMachine.validateTransition(currentStatus, targetStatus);

        sub.setStatus(targetStatus);
        sub.setCancelRequestedAt(null);
        sub.setCancelEffectiveAt(null);
        sub.setCancellationReason(null);
        sub.setAutoRenew(true);

        CompanySubscription saved = subscriptionRepository.save(sub);

        recordHistory(saved.getId(), saved.getCompanyId(), currentStatus, targetStatus,
                "Cancellation reversed by user", actor != null ? actor : "USER", UUID.randomUUID().toString());

        eventPublisher.publishSubscriptionEvent("subscription.cancellation-reversed",
                toPayload(saved, currentStatus.name(), "Cancellation reversed"), null);

        return saved;
    }

    @Transactional
    public CompanySubscription resumeSubscription(Long companyId, String actor) {
        CompanySubscription sub = getAuthoritativeSubscription(companyId)
                .orElseThrow(() -> new IllegalArgumentException("No subscription found for company: " + companyId));

        CompanySubscription.Status currentStatus = sub.getStatus();
        CompanySubscription.Status targetStatus = CompanySubscription.Status.ACTIVE;

        stateMachine.validateTransition(currentStatus, targetStatus);

        sub.setStatus(targetStatus);
        sub.setCancelRequestedAt(null);
        sub.setCancelEffectiveAt(null);
        sub.setCancellationReason(null);
        sub.setAutoRenew(true);

        CompanySubscription saved = subscriptionRepository.save(sub);

        recordHistory(saved.getId(), saved.getCompanyId(), currentStatus, targetStatus,
                "Subscription resumed", actor != null ? actor : "USER", UUID.randomUUID().toString());

        eventPublisher.publishSubscriptionEvent("subscription.resumed",
                toPayload(saved, currentStatus.name(), "Subscription resumed"), null);

        return saved;
    }

    @Transactional
    public CompanySubscription changePlan(Long companyId, String newPlanCode, boolean immediate, String actor) {
        CompanySubscription sub = getAuthoritativeSubscription(companyId)
                .orElseThrow(() -> new IllegalArgumentException("No subscription found for company: " + companyId));

        SubscriptionPlan newPlan = planRepository.findByPlanCode(newPlanCode.toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Unknown target plan code: " + newPlanCode));

        String oldPlan = sub.getPlanCode();
        sub.setPlanCode(newPlan.getPlanCode());
        sub.setPlanVersion(newPlan.getVersion());

        CompanySubscription saved = subscriptionRepository.save(sub);

        String reason = "Plan changed from " + oldPlan + " to " + newPlan.getPlanCode();
        recordHistory(saved.getId(), saved.getCompanyId(), saved.getStatus(), saved.getStatus(),
                reason, actor != null ? actor : "USER", UUID.randomUUID().toString());

        eventPublisher.publishSubscriptionEvent("subscription.plan-changed",
                toPayload(saved, saved.getStatus().name(), reason), null);

        return saved;
    }

    @Transactional
    public int expireDueSubscriptions() {
        LocalDateTime now = LocalDateTime.now();
        List<CompanySubscription> dueSubs = subscriptionRepository.findDueForExpiration(now);

        int count = 0;
        for (CompanySubscription sub : dueSubs) {
            CompanySubscription.Status oldStatus = sub.getStatus();
            if (stateMachine.canTransition(oldStatus, CompanySubscription.Status.EXPIRED)) {
                sub.setStatus(CompanySubscription.Status.EXPIRED);
                sub.setAutoRenew(false);
                subscriptionRepository.save(sub);

                recordHistory(sub.getId(), sub.getCompanyId(), oldStatus, CompanySubscription.Status.EXPIRED,
                        "Current period expired past " + sub.getCurrentPeriodEnd(), "SCHEDULER", UUID.randomUUID().toString());

                eventPublisher.publishSubscriptionEvent("subscription.expired",
                        toPayload(sub, oldStatus.name(), "Period expired"), null);

                count++;
            }
        }
        log.info("[BillingService] Expired {} subscriptions overdue at {}", count, now);
        return count;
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
        Optional<CompanySubscription> sub = getAuthoritativeSubscription(companyId);

        if (sub.isPresent() && sub.get().isEntitled()) {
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
        return getAuthoritativeSubscription(companyId);
    }

    @Transactional(readOnly = true)
    public Optional<CompanySubscription> getAuthoritativeSubscription(Long companyId) {
        // Find most recent subscription that is either ACTIVE, CANCEL_SCHEDULED, TRIALING, or PAST_DUE
        List<CompanySubscription.Status> effectiveStatuses = List.of(
                CompanySubscription.Status.ACTIVE,
                CompanySubscription.Status.CANCEL_SCHEDULED,
                CompanySubscription.Status.TRIALING,
                CompanySubscription.Status.PAST_DUE
        );

        Optional<CompanySubscription> activeOrPending = subscriptionRepository
                .findTopByCompanyIdAndStatusInOrderByCurrentPeriodEndDesc(companyId, effectiveStatuses);

        if (activeOrPending.isPresent()) {
            return activeOrPending;
        }

        // Fallback to top by period end
        return subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(companyId);
    }

    @Transactional(readOnly = true)
    public Optional<SubscriptionResponseDto> getSubscriptionSummary(Long companyId) {
        return getAuthoritativeSubscription(companyId).map(sub -> {
            SubscriptionPlan plan = planRepository.findByPlanCode(sub.getPlanCode()).orElse(null);
            return SubscriptionResponseDto.builder()
                    .id(sub.getId())
                    .companyId(sub.getCompanyId())
                    .planCode(sub.getPlanCode())
                    .planName(plan != null ? plan.getName() : sub.getPlanCode())
                    .planVersion(sub.getPlanVersion())
                    .status(sub.getStatus().name())
                    .isEntitled(sub.isEntitled())
                    .priceInr(plan != null ? plan.getPriceInr() : 0)
                    .billingCycle(plan != null ? plan.getBillingCycle() : "MONTHLY")
                    .currentPeriodStart(sub.getCurrentPeriodStart())
                    .currentPeriodEnd(sub.getCurrentPeriodEnd())
                    .trialStart(sub.getTrialStart())
                    .trialEnd(sub.getTrialEnd())
                    .cancelRequestedAt(sub.getCancelRequestedAt())
                    .cancelEffectiveAt(sub.getCancelEffectiveAt())
                    .cancellationReason(sub.getCancellationReason())
                    .autoRenew(Boolean.TRUE.equals(sub.getAutoRenew()))
                    .billingProvider(sub.getBillingProvider())
                    .jobPostingLimit(plan != null ? plan.getJobPostingLimit() : 0)
                    .featuredAllowed(plan != null && plan.isFeaturedAllowed())
                    .aiMatchingAllowed(plan != null && plan.isAiMatchingAllowed())
                    .version(sub.getVersion())
                    .build();
        });
    }

    @Transactional(readOnly = true)
    public List<SubscriptionLifecycleHistoryDto> getSubscriptionHistory(Long companyId) {
        return historyRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(h -> SubscriptionLifecycleHistoryDto.builder()
                        .id(h.getId())
                        .subscriptionId(h.getSubscriptionId())
                        .companyId(h.getCompanyId())
                        .previousStatus(h.getPreviousStatus() != null ? h.getPreviousStatus().name() : null)
                        .newStatus(h.getNewStatus().name())
                        .transitionReason(h.getTransitionReason())
                        .actorId(h.getActorId())
                        .correlationId(h.getCorrelationId())
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private void recordHistory(Long subId, Long companyId, CompanySubscription.Status prev, CompanySubscription.Status next,
                               String reason, String actor, String correlationId) {
        SubscriptionLifecycleHistory history = SubscriptionLifecycleHistory.builder()
                .subscriptionId(subId)
                .companyId(companyId)
                .previousStatus(prev)
                .newStatus(next)
                .transitionReason(reason)
                .actorId(actor)
                .correlationId(correlationId)
                .createdAt(LocalDateTime.now())
                .build();
        historyRepository.save(history);
    }

    private SubscriptionLifecycleEventPayload toPayload(CompanySubscription sub, String prevStatus, String reason) {
        return SubscriptionLifecycleEventPayload.builder()
                .subscriptionId(sub.getId())
                .companyId(sub.getCompanyId())
                .planCode(sub.getPlanCode())
                .planVersion(sub.getPlanVersion())
                .previousStatus(prevStatus)
                .newStatus(sub.getStatus().name())
                .transitionReason(reason)
                .currentPeriodStart(sub.getCurrentPeriodStart())
                .currentPeriodEnd(sub.getCurrentPeriodEnd())
                .cancelEffectiveAt(sub.getCancelEffectiveAt())
                .actorId("SYSTEM")
                .build();
    }

    @Transactional
    public Map<String, Object> processRazorpayWebhookEvent(String rawPayload, String signature, String headerEventId, String eventTypeHeader) {
        String eventId = null;
        String eventType = eventTypeHeader != null ? eventTypeHeader : "unknown";
        Long companyId = null;
        String planCode = "PREMIUM";
        int amountInr = 0;
        String paymentId = "unknown";

        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            if (StringUtils.hasText(headerEventId)) {
                eventId = headerEventId.trim();
            } else if (root.has("id") && StringUtils.hasText(root.get("id").asText())) {
                eventId = root.get("id").asText().trim();
            }

            if (root.has("event") && StringUtils.hasText(root.get("event").asText())) {
                eventType = root.get("event").asText().trim();
            }

            JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
            if (!paymentEntity.isMissingNode() && !paymentEntity.isNull()) {
                paymentId = paymentEntity.path("id").asText("unknown");
                long amountPaise = paymentEntity.path("amount").asLong(0);
                amountInr = (int) (amountPaise / 100);
                JsonNode notes = paymentEntity.path("notes");
                if (notes.has("companyId")) {
                    companyId = notes.get("companyId").asLong();
                } else if (notes.has("company_id")) {
                    companyId = notes.get("company_id").asLong();
                }
                if (notes.has("planCode")) {
                    planCode = notes.get("planCode").asText("PREMIUM");
                } else if (notes.has("plan_code")) {
                    planCode = notes.get("plan_code").asText("PREMIUM");
                }
            }

            if (companyId == null) {
                JsonNode subEntity = root.path("payload").path("subscription").path("entity");
                if (!subEntity.isMissingNode() && !subEntity.isNull()) {
                    JsonNode notes = subEntity.path("notes");
                    if (notes.has("companyId")) {
                        companyId = notes.get("companyId").asLong();
                    }
                    if (notes.has("planCode")) {
                        planCode = notes.get("planCode").asText("PREMIUM");
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse Razorpay webhook payload: {}", e.getMessage());
            throw new IllegalArgumentException("Malformed JSON in webhook payload");
        }

        if (eventId == null || eventId.isBlank()) {
            eventId = "evt_hash_" + UUID.nameUUIDFromBytes(rawPayload.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("eventId", eventId);
        result.put("eventType", eventType);

        // Idempotency check: If key already exists, return duplicate response without repeating side-effects
        Optional<PaymentRecord> existing = paymentRepository.findByIdempotencyKey(eventId);
        if (existing.isPresent()) {
            log.info("Idempotent replay detected for Razorpay webhook event: {}", eventId);
            result.put("status", "duplicate");
            result.put("message", "Event already processed");
            return result;
        }

        // Apply authoritative business state transitions
        if ("payment.captured".equalsIgnoreCase(eventType) || "order.paid".equalsIgnoreCase(eventType) || "subscription.activated".equalsIgnoreCase(eventType)) {
            if (companyId != null) {
                checkout(CheckoutRequest.builder().companyId(companyId).planCode(planCode).build());
            }

            PaymentRecord record = PaymentRecord.builder()
                    .transactionId(paymentId)
                    .companyId(companyId != null ? companyId : 0L)
                    .amountInr(amountInr)
                    .gatewayProvider("RAZORPAY")
                    .status(PaymentRecord.Status.SUCCESS)
                    .idempotencyKey(eventId)
                    .build();
            paymentRepository.save(record);
            result.put("status", "processed");
            result.put("message", "Payment captured and subscription updated");
        } else if ("subscription.cancelled".equalsIgnoreCase(eventType)) {
            if (companyId != null) {
                cancelSubscription(companyId, true, "Cancelled via Razorpay webhook", "SYSTEM");
            }
            result.put("status", "processed");
            result.put("message", "Subscription cancelled");
        } else if ("payment.failed".equalsIgnoreCase(eventType)) {
            PaymentRecord record = PaymentRecord.builder()
                    .transactionId(paymentId)
                    .companyId(companyId != null ? companyId : 0L)
                    .amountInr(amountInr)
                    .gatewayProvider("RAZORPAY")
                    .status(PaymentRecord.Status.FAILED)
                    .idempotencyKey(eventId)
                    .build();
            paymentRepository.save(record);
            result.put("status", "processed");
            result.put("message", "Payment failure recorded");
        } else {
            result.put("status", "ignored");
            result.put("message", "Event not subscribed for subscription side effects");
        }

        return result;
    }

}
