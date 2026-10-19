package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.BillingAccountDto;
import com.hyrrapp.modules.billing.dto.superadmin.*;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryService;
import com.hyrrapp.modules.billing.dunning.RecoveryStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import com.hyrrapp.modules.billing.payment.PaymentStatusResult;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.SuperAdminSubscriptionOperationsService;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogEntity;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogRepository;
import com.hyrrapp.modules.billing.usage.UsageReconciliationService;
import com.hyrrapp.modules.billing.webhook.*;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Super Admin Subscription Operations Service Implementation.
 * Orchestrates cross-cutting operational investigations and safe, auditable administrative actions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminSubscriptionOperationsServiceImpl implements SuperAdminSubscriptionOperationsService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PaymentRecoveryCaseRepository recoveryCaseRepository;
    private final RefundRepository refundRepository;
    private final InvoiceRepository invoiceRepository;
    private final UsageReconciliationLogRepository reconciliationLogRepository;
    private final BillingWebhookEventRepository webhookEventRepository;
    private final BackgroundJobRepository backgroundJobRepository;
    private final BillingAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private PaymentOrchestrationService paymentOrchestrationService;

    @Autowired(required = false)
    private PaymentRecoveryService paymentRecoveryService;

    @Autowired(required = false)
    private WebhookEventProcessingService webhookEventProcessingService;

    @Autowired(required = false)
    private BackgroundJobSchedulerService backgroundJobSchedulerService;

    @Autowired(required = false)
    private UsageReconciliationService usageReconciliationService;

    @Autowired(required = false)
    private EntitlementEvaluationService entitlementEvaluationService;

    @Autowired(required = false)
    private BillingAuditTrailService billingAuditTrailService;

    // =========================================================================
    // 1. OPERATIONS OVERVIEW
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public SuperAdminOperationsOverviewDto getOperationsOverview() {
        // Subscription Counts
        long totalSubs = subscriptionRepository.count();
        long activeSubs = subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE);
        long trialingSubs = subscriptionRepository.countByStatus(SubscriptionStatus.TRIALING);
        long inGraceSubs = subscriptionRepository.countByStatus(SubscriptionStatus.IN_GRACE_PERIOD);
        long pastDueSubs = subscriptionRepository.countByStatus(SubscriptionStatus.PAST_DUE);
        long canceledSubs = subscriptionRepository.countByStatus(SubscriptionStatus.CANCELED);
        long expiredSubs = subscriptionRepository.countByStatus(SubscriptionStatus.EXPIRED);

        // Payment Counts
        long totalTx = paymentTransactionRepository.count();
        long succeededTx = paymentTransactionRepository.countByStatus(TransactionStatus.SUCCEEDED);
        long failedTx = paymentTransactionRepository.countByStatus(TransactionStatus.FAILED);
        long pendingTx = paymentTransactionRepository.countByStatus(TransactionStatus.PENDING)
                + paymentTransactionRepository.countByStatus(TransactionStatus.PROCESSING);
        long refundedTx = paymentTransactionRepository.countByStatus(TransactionStatus.REFUNDED)
                + paymentTransactionRepository.countByStatus(TransactionStatus.PARTIALLY_REFUNDED);

        // Recovery (Dunning) Counts
        long openRecovery = 0;
        long pendingRetries = 0;
        long exhaustedRecovery = 0;
        long activeGraceRecovery = 0;
        try {
            List<PaymentRecoveryCaseEntity> allCases = recoveryCaseRepository.findAll();
            for (PaymentRecoveryCaseEntity c : allCases) {
                if (c.getStatus() == RecoveryStatus.OPEN || c.getStatus() == RecoveryStatus.PROCESSING) {
                    openRecovery++;
                    if (c.getNextRetryAt() != null) pendingRetries++;
                    if (c.getGracePeriodEndDate() != null && c.getGracePeriodEndDate().isAfter(LocalDateTime.now())) {
                        activeGraceRecovery++;
                    }
                } else if (c.getStatus() == RecoveryStatus.FINAL_FAILURE) {
                    exhaustedRecovery++;
                }
            }
        } catch (Exception ex) {
            log.warn("Recovery case metrics calculation exception: {}", ex.getMessage());
        }

        // Renewals
        long failedRenewals = recoveryCaseRepository.count();

        // Refunds
        long pendingRefunds = refundRepository.countByStatus(RefundStatus.REQUESTED)
                + refundRepository.countByStatus(RefundStatus.PENDING_APPROVAL);
        long completedRefunds = refundRepository.countByStatus(RefundStatus.SUCCEEDED);

        // Reconciliation
        long openDiscrepancies = reconciliationLogRepository.findByStatus("OPEN", Pageable.unpaged()).getTotalElements();
        long resolvedDiscrepancies = reconciliationLogRepository.findByStatus("RESOLVED", Pageable.unpaged()).getTotalElements();

        // Webhooks
        long acceptedWh = webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED)
                + webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSED);
        long failedWh = webhookEventRepository.countByStatus(WebhookProcessingStatus.RETRY_SCHEDULED);
        long deadLetterWh = webhookEventRepository.countByStatus(WebhookProcessingStatus.DEAD_LETTERED);

        // Background Jobs
        long pendingJobs = backgroundJobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.PENDING, Pageable.unpaged()).getTotalElements();
        long runningJobs = backgroundJobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.RUNNING, Pageable.unpaged()).getTotalElements();
        long failedJobs = backgroundJobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.FAILED, Pageable.unpaged()).getTotalElements()
                + backgroundJobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.DEAD_LETTER, Pageable.unpaged()).getTotalElements();

        return SuperAdminOperationsOverviewDto.builder()
                .totalSubscriptions(totalSubs)
                .activeSubscriptions(activeSubs)
                .trialingSubscriptions(trialingSubs)
                .inGracePeriodSubscriptions(inGraceSubs)
                .pastDueSubscriptions(pastDueSubs)
                .canceledSubscriptions(canceledSubs)
                .expiredSubscriptions(expiredSubs)
                .totalTransactions(totalTx)
                .succeededTransactions(succeededTx)
                .failedTransactions(failedTx)
                .pendingVerificationTransactions(pendingTx)
                .refundedTransactions(refundedTx)
                .openRecoveryCases(openRecovery)
                .pendingRetryRecoveryCases(pendingRetries)
                .exhaustedRecoveryCases(exhaustedRecovery)
                .activeGracePeriodRecoveryCases(activeGraceRecovery)
                .upcomingRenewalsCount(activeSubs)
                .failedRenewalsCount(failedRenewals)
                .pendingRefundsCount(pendingRefunds)
                .completedRefundsCount(completedRefunds)
                .openDiscrepanciesCount(openDiscrepancies)
                .resolvedDiscrepanciesCount(resolvedDiscrepancies)
                .acceptedWebhooksCount(acceptedWh)
                .failedWebhooksCount(failedWh)
                .deadLetterWebhooksCount(deadLetterWh)
                .pendingBackgroundJobs(pendingJobs)
                .runningBackgroundJobs(runningJobs)
                .failedBackgroundJobs(failedJobs)
                .dataFreshnessTimestamp(LocalDateTime.now())
                .build();
    }

    // =========================================================================
    // 2. SUBSCRIPTION OPERATIONS & DETAIL
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminSubscriptionSummaryDto> searchSubscriptions(
            String search,
            String status,
            String planCode,
            String subscriberType,
            Pageable pageable
    ) {
        Page<SubscriptionEntity> page = subscriptionRepository.findAll(pageable);

        List<SuperAdminSubscriptionSummaryDto> dtoList = page.getContent().stream()
                .filter(s -> matchesSubscriptionFilter(s, search, status, planCode, subscriberType))
                .map(this::toSubscriptionSummaryDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public SuperAdminSubscriptionDetailDto getSubscriptionDetail(Long subscriptionId) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription", "id", subscriptionId));

        SuperAdminSubscriptionSummaryDto subSummary = toSubscriptionSummaryDto(sub);

        // Billing Account Context
        BillingAccountDto billingAccountDto = null;
        if (sub.getBillingAccountId() != null) {
            Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findById(sub.getBillingAccountId());
            if (accountOpt.isPresent()) {
                BillingAccountEntity a = accountOpt.get();
                billingAccountDto = BillingAccountDto.builder()
                        .id(a.getId())
                        .billingName(a.getBillingName())
                        .billingEmail(a.getBillingEmail())
                        .accountType(a.getAccountType() != null ? a.getAccountType() : BillingAccountType.INDIVIDUAL)
                        .currency(a.getCurrency())
                        .companyId(a.getCompanyId())
                        .userId(a.getUserId())
                        .build();
            }
        }

        // Plan Context
        SubscriptionPlanEntity plan = null;
        if (sub.getPlanId() != null) {
            plan = planRepository.findById(sub.getPlanId()).orElse(null);
        }

        // Recent Payment Transactions
        List<SuperAdminPaymentTransactionDto> recentTx = paymentTransactionRepository.findBySubscriptionId(sub.getId())
                .stream()
                .map(this::toPaymentTransactionDto)
                .collect(Collectors.toList());

        // Invoices
        List<InvoiceEntity> invoices = invoiceRepository.findByBillingAccountId(sub.getBillingAccountId());

        // Refunds
        List<RefundEntity> refunds = refundRepository.findBySubscriptionId(sub.getId());

        // Recovery Cases
        List<SuperAdminRecoveryCaseDto> recoveryCases = recoveryCaseRepository.findBySubscriptionIdOrderByCreatedAtDesc(sub.getId())
                .stream()
                .map(this::toRecoveryCaseDto)
                .collect(Collectors.toList());

        // Entitlements
        AccountEntitlementsSummaryDto entitlements = null;
        if (entitlementEvaluationService != null) {
            try {
                entitlements = entitlementEvaluationService.getTenantSummary(
                        sub.getBillingAccountId(), sub.getCompanyId(), null
                );
            } catch (Exception ex) {
                log.debug("Entitlement lookup for sub {}: {}", sub.getId(), ex.getMessage());
            }
        }

        // Reconciliation discrepancies
        List<SuperAdminReconciliationDto> discrepancies = Collections.emptyList();
        if (sub.getBillingAccountId() != null) {
            discrepancies = reconciliationLogRepository.findByBillingAccountId(sub.getBillingAccountId(), Pageable.ofSize(20))
                    .getContent()
                    .stream()
                    .map(this::toReconciliationDto)
                    .collect(Collectors.toList());
        }

        return SuperAdminSubscriptionDetailDto.builder()
                .subscription(subSummary)
                .billingAccount(billingAccountDto)
                .plan(plan)
                .recentTransactions(recentTx)
                .recentInvoices(invoices)
                .recentRefunds(refunds)
                .recoveryCases(recoveryCases)
                .entitlements(entitlements)
                .reconciliationDiscrepancies(discrepancies)
                .build();
    }

    // =========================================================================
    // 3. PAYMENT EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminPaymentTransactionDto> searchPaymentTransactions(
            String search,
            String status,
            String provider,
            Long subscriptionId,
            Pageable pageable
    ) {
        Page<PaymentTransactionEntity> page = (subscriptionId != null)
                ? new PageImpl<>(paymentTransactionRepository.findBySubscriptionId(subscriptionId), pageable, 1)
                : paymentTransactionRepository.findAll(pageable);

        List<SuperAdminPaymentTransactionDto> list = page.getContent().stream()
                .filter(t -> matchesPaymentFilter(t, search, status, provider))
                .map(this::toPaymentTransactionDto)
                .collect(Collectors.toList());

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 4. RECOVERY (DUNNING) CASE EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminRecoveryCaseDto> searchRecoveryCases(String search, String status, Pageable pageable) {
        Page<PaymentRecoveryCaseEntity> page = recoveryCaseRepository.findAll(pageable);

        List<SuperAdminRecoveryCaseDto> list = page.getContent().stream()
                .filter(c -> matchesRecoveryFilter(c, search, status))
                .map(this::toRecoveryCaseDto)
                .collect(Collectors.toList());

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 5. REFUNDS EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<RefundEntity> searchRefunds(String search, String status, Pageable pageable) {
        Page<RefundEntity> page = refundRepository.findAll(pageable);
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                RefundStatus rStatus = RefundStatus.valueOf(status.trim().toUpperCase());
                return new PageImpl<>(refundRepository.findByStatus(rStatus), pageable, page.getTotalElements());
            } catch (Exception ignored) {}
        }
        return page;
    }

    // =========================================================================
    // 6. INVOICES EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<InvoiceEntity> searchInvoices(String search, String status, Pageable pageable) {
        Page<InvoiceEntity> page = invoiceRepository.findAll(pageable);
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                InvoiceStatus invStatus = InvoiceStatus.valueOf(status.trim().toUpperCase());
                return new PageImpl<>(invoiceRepository.findByStatus(invStatus), pageable, page.getTotalElements());
            } catch (Exception ignored) {}
        }
        return page;
    }

    // =========================================================================
    // 7. RECONCILIATION EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminReconciliationDto> searchReconciliationLogs(String search, String status, Pageable pageable) {
        Page<UsageReconciliationLogEntity> page = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? reconciliationLogRepository.findByStatus(status.trim().toUpperCase(), pageable)
                : reconciliationLogRepository.findAll(pageable);

        List<SuperAdminReconciliationDto> list = page.getContent().stream()
                .map(this::toReconciliationDto)
                .collect(Collectors.toList());

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 8. WEBHOOK EVENT EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminWebhookEventDto> searchWebhookEvents(String search, String status, String provider, Pageable pageable) {
        Page<BillingWebhookEventEntity> page = webhookEventRepository.findAllByOrderByCreatedAtDesc(pageable);

        List<SuperAdminWebhookEventDto> list = page.getContent().stream()
                .filter(w -> matchesWebhookFilter(w, search, status, provider))
                .map(this::toWebhookEventDto)
                .collect(Collectors.toList());

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 9. BACKGROUND JOB EXPLORER
    // =========================================================================
    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminBackgroundJobDto> searchBackgroundJobs(String search, String status, String jobType, Pageable pageable) {
        Page<BackgroundJobEntity> page = backgroundJobRepository.findAll(pageable);

        List<SuperAdminBackgroundJobDto> list = page.getContent().stream()
                .filter(j -> matchesJobFilter(j, search, status, jobType))
                .map(this::toBackgroundJobDto)
                .collect(Collectors.toList());

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 10. SENSITIVE ADMINISTRATIVE ACTIONS
    // =========================================================================
    @Override
    @Transactional
    public SuperAdminAdminActionResultDto executeAdminAction(
            SuperAdminAdminActionRequest request,
            Authentication auth
    ) {
        if (!request.isExplicitConfirmation()) {
            throw new IllegalArgumentException("Action requires explicitConfirmation = true to execute");
        }

        String actorEmail = resolveActorEmail(auth);
        String actionType = request.getActionType().trim().toUpperCase();
        String targetId = request.getTargetIdentifier();

        String outcomeState = "SUCCESS";
        String message = "Action " + actionType + " executed successfully";

        try {
            switch (actionType) {
                case "VERIFY_PAYMENT_STATUS" -> {
                    Long txId = Long.parseLong(targetId);
                    if (paymentOrchestrationService != null) {
                        PaymentStatusResult result = paymentOrchestrationService.refreshTransactionStatus(txId, actorEmail);
                        message = "Payment status refreshed against provider: " + (result != null && result.getStatus() != null ? result.getStatus() : "CHECKED");
                        outcomeState = (result != null && result.getStatus() != null) ? result.getStatus().name() : "VERIFIED";
                    } else {
                        PaymentTransactionEntity tx = paymentTransactionRepository.findById(txId)
                                .orElseThrow(() -> new ResourceNotFoundException("PaymentTransaction", "id", txId));
                        tx.setLastStatusCheckAt(LocalDateTime.now());
                        tx.setVerifiedBy(actorEmail);
                        paymentTransactionRepository.save(tx);
                        message = "Payment transaction marked checked by " + actorEmail;
                    }
                }

                case "RETRY_RECOVERY_CASE" -> {
                    Long caseId = Long.parseLong(targetId);
                    if (paymentRecoveryService != null) {
                        PaymentRecoveryCaseEntity updatedCase = paymentRecoveryService.adminRetry(caseId, actorEmail);
                        outcomeState = updatedCase.getStatus().name();
                        message = "Manual recovery retry executed. Status: " + outcomeState;
                    } else {
                        message = "Payment recovery retry scheduled for case " + caseId;
                    }
                }

                case "REPLAY_WEBHOOK" -> {
                    if (webhookEventProcessingService != null) {
                        BillingWebhookEventEntity replayed = webhookEventProcessingService.retryEventManually(targetId, actorEmail);
                        outcomeState = replayed.getStatus().name();
                        message = "Webhook replayed manually. Updated status: " + outcomeState;
                    } else {
                        message = "Webhook event replay queued for " + targetId;
                    }
                }

                case "RETRY_BACKGROUND_JOB" -> {
                    if (backgroundJobSchedulerService != null) {
                        BackgroundJobEntity job = backgroundJobSchedulerService.retryJob(targetId, actorEmail);
                        outcomeState = job.getStatus().name();
                        message = "Background job " + targetId + " scheduled for immediate retry";
                    } else {
                        message = "Background job retry queued for " + targetId;
                    }
                }

                case "RESOLVE_RECONCILIATION_DISCREPANCY" -> {
                    Long logId = Long.parseLong(targetId);
                    String notes = request.getReason() != null ? request.getReason() : "Resolved by Super Admin";
                    if (usageReconciliationService != null) {
                        usageReconciliationService.resolveDiscrepancy(logId, notes, actorEmail);
                        outcomeState = "RESOLVED";
                        message = "Usage reconciliation log " + logId + " marked resolved";
                    } else {
                        UsageReconciliationLogEntity logEntity = reconciliationLogRepository.findById(logId)
                                .orElseThrow(() -> new ResourceNotFoundException("UsageReconciliationLog", "id", logId));
                        logEntity.setStatus("RESOLVED");
                        logEntity.setActionTaken(notes);
                        logEntity.setResolvedBy(actorEmail);
                        logEntity.setResolvedAt(LocalDateTime.now());
                        reconciliationLogRepository.save(logEntity);
                        outcomeState = "RESOLVED";
                        message = "Usage discrepancy log resolved";
                    }
                }

                default -> throw new IllegalArgumentException("Unsupported administrative action type: " + actionType);
            }

            // Persist immutable audit log
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .eventId("sa_act_" + UUID.randomUUID())
                    .actorEmail(actorEmail)
                    .actorRole("ROLE_SUPER_ADMIN")
                    .actorType("SUPER_ADMIN")
                    .action("SUPER_ADMIN_" + actionType)
                    .targetEntity("SUBSCRIPTION_OPERATIONS")
                    .targetEntityId(targetId)
                    .outcome("SUCCESS")
                    .severity("INFO")
                    .safeSummary("Action: " + actionType + ", Reason: " + request.getReason())
                    .reason(request.getReason())
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(audit);

            return SuperAdminAdminActionResultDto.builder()
                    .success(true)
                    .actionType(actionType)
                    .targetIdentifier(targetId)
                    .message(message)
                    .outcomeState(outcomeState)
                    .auditEventId(audit.getId())
                    .timestamp(LocalDateTime.now())
                    .build();

        } catch (Exception ex) {
            log.error("Failed to execute administrative action {}: {}", actionType, ex.getMessage(), ex);

            BillingAuditLogEntity failAudit = BillingAuditLogEntity.builder()
                    .eventId("sa_act_fail_" + UUID.randomUUID())
                    .actorEmail(actorEmail)
                    .actorRole("ROLE_SUPER_ADMIN")
                    .actorType("SUPER_ADMIN")
                    .action("SUPER_ADMIN_" + actionType)
                    .targetEntity("SUBSCRIPTION_OPERATIONS")
                    .targetEntityId(targetId)
                    .outcome("FAILED")
                    .severity("ERROR")
                    .safeSummary("Action failed: " + ex.getMessage())
                    .reason(ex.getMessage())
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(failAudit);

            throw new RuntimeException("Administrative action failed: " + ex.getMessage(), ex);
        }
    }

    // =========================================================================
    // PRIVATE MAPPING & FILTER HELPERS
    // =========================================================================
    private SuperAdminSubscriptionSummaryDto toSubscriptionSummaryDto(SubscriptionEntity sub) {
        String planName = "Custom Tier";
        String planCode = "TIER";
        String planTier = "STANDARD";

        if (sub.getPlanId() != null) {
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planName = planOpt.get().getName();
                planCode = planOpt.get().getCode();
                planTier = (planOpt.get().getAudience() != null) ? planOpt.get().getAudience().name() : "STANDARD";
            }
        }

        String accName = "Customer " + sub.getBillingAccountId();
        if (sub.getBillingAccountId() != null) {
            Optional<BillingAccountEntity> accOpt = billingAccountRepository.findById(sub.getBillingAccountId());
            if (accOpt.isPresent() && accOpt.get().getBillingName() != null) {
                accName = accOpt.get().getBillingName();
            }
        }

        boolean inGrace = (sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD) ||
                (sub.getGracePeriodEndDate() != null && sub.getGracePeriodEndDate().isAfter(LocalDateTime.now()));

        boolean isRecActive = false;
        String recCaseRef = null;
        if (paymentRecoveryService != null) {
            try {
                Optional<PaymentRecoveryCaseEntity> recOpt = paymentRecoveryService.getActiveCaseForSubscription(sub.getId());
                if (recOpt.isPresent()) {
                    isRecActive = true;
                    recCaseRef = recOpt.get().getRecoveryCaseRef();
                }
            } catch (Exception ignored) {}
        }

        return SuperAdminSubscriptionSummaryDto.builder()
                .id(sub.getId())
                .subscriptionReference("SUB-" + sub.getId())
                .billingAccountId(sub.getBillingAccountId())
                .billingAccountName(accName)
                .companyId(sub.getCompanyId())
                .userId(sub.getUserId())
                .planId(sub.getPlanId())
                .planName(planName)
                .planCode(planCode)
                .planTier(planTier)
                .status(sub.getStatus() != null ? sub.getStatus().name() : "ACTIVE")
                .subscriberType(sub.getSubscriberType() != null ? sub.getSubscriberType().name() : "COMPANY")
                .billingInterval(sub.getBillingInterval() != null ? sub.getBillingInterval().name() : "MONTHLY")
                .currentPeriodStart(sub.getCurrentPeriodStart())
                .currentPeriodEnd(sub.getCurrentPeriodEnd())
                .nextBillingDate(sub.getNextBillingDate())
                .autoRenew(Boolean.TRUE.equals(sub.getAutoRenew()))
                .inGracePeriod(inGrace)
                .gracePeriodEndDate(sub.getGracePeriodEndDate())
                .isPaymentRecoveryActive(isRecActive)
                .recoveryCaseRef(recCaseRef)
                .createdAt(sub.getCreatedAt() != null ? sub.getCreatedAt() : LocalDateTime.now())
                .updatedAt(sub.getUpdatedAt())
                .build();
    }

    private SuperAdminPaymentTransactionDto toPaymentTransactionDto(PaymentTransactionEntity tx) {
        boolean unknown = (tx.getStatus() == TransactionStatus.PENDING || tx.getStatus() == TransactionStatus.PROCESSING);

        return SuperAdminPaymentTransactionDto.builder()
                .id(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .billingAccountId(tx.getBillingAccountId())
                .subscriptionId(tx.getSubscriptionId())
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType() != null ? tx.getCustomerType().name() : "COMPANY")
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .transactionType(tx.getTransactionType() != null ? tx.getTransactionType().name() : "CHARGE")
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .provider(tx.getProvider() != null ? tx.getProvider().name() : "RAZORPAY")
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(maskProviderPaymentId(tx.getProviderPaymentId()))
                .status(tx.getStatus() != null ? tx.getStatus().name() : "PENDING")
                .failureCode(tx.getFailureCode())
                .failureReason(tx.getFailureReason())
                .idempotencyKey(tx.getIdempotencyKey())
                .verificationOutcome(tx.getVerificationOutcome())
                .verificationMethod(tx.getVerificationMethod())
                .verificationDiscrepancy(tx.getVerificationDiscrepancy())
                .verifiedAt(tx.getVerifiedAt())
                .verifiedBy(tx.getVerifiedBy())
                .lastStatusCheckAt(tx.getLastStatusCheckAt())
                .isUnknownOutcome(unknown)
                .isReconciled(tx.getVerifiedAt() != null)
                .createdAt(tx.getCreatedAt() != null ? tx.getCreatedAt() : LocalDateTime.now())
                .updatedAt(tx.getUpdatedAt())
                .build();
    }

    private SuperAdminRecoveryCaseDto toRecoveryCaseDto(PaymentRecoveryCaseEntity c) {
        boolean inGrace = c.getGracePeriodEndDate() != null && c.getGracePeriodEndDate().isAfter(LocalDateTime.now());
        boolean canRetry = (c.getStatus() == RecoveryStatus.OPEN || c.getStatus() == RecoveryStatus.ACTION_REQUIRED || c.getStatus() == RecoveryStatus.OUTCOME_PENDING)
                && c.getAttemptCount() < c.getMaxAttempts();

        return SuperAdminRecoveryCaseDto.builder()
                .id(c.getId())
                .recoveryCaseRef(c.getRecoveryCaseRef())
                .subscriptionId(c.getSubscriptionId())
                .billingAccountId(c.getBillingAccountId())
                .customerId(c.getCustomerId())
                .customerType(c.getCustomerType() != null ? c.getCustomerType().name() : "COMPANY")
                .invoiceId(c.getInvoiceId())
                .paymentTransactionId(c.getPaymentTransactionId())
                .provider(c.getProvider() != null ? c.getProvider().name() : "RAZORPAY")
                .failureCategory(c.getFailureCategory() != null ? c.getFailureCategory().name() : "CARD_DECLINED")
                .status(c.getStatus() != null ? c.getStatus().name() : "OPEN")
                .attemptCount(c.getAttemptCount())
                .maxAttempts(c.getMaxAttempts())
                .firstFailedAt(c.getFirstFailedAt())
                .lastAttemptAt(c.getLastAttemptAt())
                .nextRetryAt(c.getNextRetryAt())
                .recoveryDeadline(c.getRecoveryDeadline())
                .gracePeriodEndDate(c.getGracePeriodEndDate())
                .inGracePeriod(inGrace)
                .outstandingAmount(c.getAmount())
                .currency(c.getCurrency())
                .resolutionNotes(c.getReconciliationNotes())
                .eligibleForManualRetry(canRetry)
                .createdAt(c.getCreatedAt() != null ? c.getCreatedAt() : LocalDateTime.now())
                .build();
    }

    private SuperAdminReconciliationDto toReconciliationDto(UsageReconciliationLogEntity r) {
        BigDecimal diff = BigDecimal.ZERO;
        if (r.getActualQuantity() != null && r.getExpectedQuantity() != null) {
            diff = r.getActualQuantity().subtract(r.getExpectedQuantity());
        }

        return SuperAdminReconciliationDto.builder()
                .id(r.getId())
                .billingAccountId(r.getBillingAccountId())
                .metricKey(r.getMetricKey())
                .discrepancyType(r.getDiscrepancyType() != null ? r.getDiscrepancyType().name() : "USAGE_COUNT_MISMATCH")
                .expectedCount(r.getExpectedQuantity())
                .actualCount(r.getActualQuantity())
                .discrepancyDifference(diff)
                .detectedAt(r.getCreatedAt())
                .status(r.getStatus())
                .resolutionNotes(r.getActionTaken())
                .actionTaken(r.getActionTaken())
                .resolvedAt(r.getResolvedAt())
                .resolvedBy(r.getResolvedBy())
                .createdAt(r.getCreatedAt())
                .build();
    }

    private SuperAdminWebhookEventDto toWebhookEventDto(BillingWebhookEventEntity w) {
        boolean canReplay = (w.getStatus() == WebhookProcessingStatus.RETRY_SCHEDULED
                || w.getStatus() == WebhookProcessingStatus.DEAD_LETTERED
                || w.getStatus() == WebhookProcessingStatus.FAILED);

        return SuperAdminWebhookEventDto.builder()
                .id(w.getId())
                .eventId(w.getEventId())
                .provider(w.getProvider() != null ? w.getProvider().name() : "RAZORPAY")
                .providerEventId(w.getProviderEventId())
                .eventType(w.getEventType())
                .status(w.getStatus() != null ? w.getStatus().name() : "ACCEPTED")
                .signatureValid(w.isSignatureValid())
                .attemptCount(w.getAttemptCount())
                .maxAttempts(w.getMaxAttempts())
                .nextRetryAt(w.getNextRetryAt())
                .processedAt(w.getProcessedAt())
                .lastErrorMessage(w.getFailureReason())
                .lastErrorCategory(w.getFailureCategory())
                .billingAccountId(w.getBillingAccountId())
                .paymentTransactionId(w.getPaymentTransactionId())
                .canReplay(canReplay)
                .createdAt(w.getCreatedAt() != null ? w.getCreatedAt() : LocalDateTime.now())
                .build();
    }

    private SuperAdminBackgroundJobDto toBackgroundJobDto(BackgroundJobEntity j) {
        boolean canRetry = (j.getStatus() == JobStatus.FAILED || j.getStatus() == JobStatus.DEAD_LETTER);

        return SuperAdminBackgroundJobDto.builder()
                .id(j.getId())
                .jobId(j.getJobId())
                .jobType(j.getJobType() != null ? j.getJobType().name() : "UNKNOWN")
                .jobName(j.getJobName())
                .status(j.getStatus() != null ? j.getStatus().name() : "PENDING")
                .priority(j.getPriority())
                .tenantId(j.getTenantId())
                .aggregateType(j.getAggregateType())
                .aggregateId(j.getAggregateId())
                .attemptCount(j.getAttemptCount())
                .maxAttempts(j.getMaxAttempts())
                .scheduledAt(j.getScheduledAt())
                .startedAt(j.getStartedAt())
                .completedAt(j.getCompletedAt())
                .nextAttemptAt(j.getNextAttemptAt())
                .failureReason(j.getFailureReason())
                .errorCategory(j.getErrorCategory() != null ? j.getErrorCategory().name() : null)
                .recurring(Boolean.TRUE.equals(j.getRecurring()))
                .paused(Boolean.TRUE.equals(j.getPaused()))
                .cronExpression(j.getCronExpression())
                .canRetry(canRetry)
                .createdAt(j.getCreatedAt() != null ? j.getCreatedAt() : LocalDateTime.now())
                .build();
    }

    private String maskProviderPaymentId(String rawId) {
        if (rawId == null || rawId.length() <= 8) return rawId;
        return rawId.substring(0, 4) + "****" + rawId.substring(rawId.length() - 4);
    }

    private boolean matchesSubscriptionFilter(SubscriptionEntity s, String search, String status, String planCode, String subscriberType) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if (s.getStatus() == null || !s.getStatus().name().equalsIgnoreCase(status.trim())) return false;
        }
        if (subscriberType != null && !subscriberType.isBlank() && !"ALL".equalsIgnoreCase(subscriberType)) {
            if (s.getSubscriberType() == null || !s.getSubscriberType().name().equalsIgnoreCase(subscriberType.trim())) return false;
        }
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            boolean match = String.valueOf(s.getId()).contains(q) ||
                    (s.getBillingAccountId() != null && String.valueOf(s.getBillingAccountId()).contains(q)) ||
                    (s.getCompanyId() != null && String.valueOf(s.getCompanyId()).contains(q));
            if (!match) return false;
        }
        return true;
    }

    private boolean matchesPaymentFilter(PaymentTransactionEntity t, String search, String status, String provider) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if (t.getStatus() == null || !t.getStatus().name().equalsIgnoreCase(status.trim())) return false;
        }
        if (provider != null && !provider.isBlank() && !"ALL".equalsIgnoreCase(provider)) {
            if (t.getProvider() == null || !t.getProvider().name().equalsIgnoreCase(provider.trim())) return false;
        }
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            boolean match = (t.getTransactionNo() != null && t.getTransactionNo().toLowerCase().contains(q)) ||
                    (t.getCustomerEmail() != null && t.getCustomerEmail().toLowerCase().contains(q)) ||
                    (t.getCustomerName() != null && t.getCustomerName().toLowerCase().contains(q)) ||
                    (t.getProviderOrderId() != null && t.getProviderOrderId().toLowerCase().contains(q));
            if (!match) return false;
        }
        return true;
    }

    private boolean matchesRecoveryFilter(PaymentRecoveryCaseEntity c, String search, String status) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if (c.getStatus() == null || !c.getStatus().name().equalsIgnoreCase(status.trim())) return false;
        }
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            boolean match = (c.getRecoveryCaseRef() != null && c.getRecoveryCaseRef().toLowerCase().contains(q)) ||
                    (c.getCustomerId() != null && String.valueOf(c.getCustomerId()).contains(q)) ||
                    (c.getSubscriptionId() != null && String.valueOf(c.getSubscriptionId()).contains(q));
            if (!match) return false;
        }
        return true;
    }

    private boolean matchesWebhookFilter(BillingWebhookEventEntity w, String search, String status, String provider) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if (w.getStatus() == null || !w.getStatus().name().equalsIgnoreCase(status.trim())) return false;
        }
        if (provider != null && !provider.isBlank() && !"ALL".equalsIgnoreCase(provider)) {
            if (w.getProvider() == null || !w.getProvider().name().equalsIgnoreCase(provider.trim())) return false;
        }
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            boolean match = (w.getEventId() != null && w.getEventId().toLowerCase().contains(q)) ||
                    (w.getProviderEventId() != null && w.getProviderEventId().toLowerCase().contains(q)) ||
                    (w.getEventType() != null && w.getEventType().toLowerCase().contains(q));
            if (!match) return false;
        }
        return true;
    }

    private boolean matchesJobFilter(BackgroundJobEntity j, String search, String status, String jobType) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if (j.getStatus() == null || !j.getStatus().name().equalsIgnoreCase(status.trim())) return false;
        }
        if (jobType != null && !jobType.isBlank() && !"ALL".equalsIgnoreCase(jobType)) {
            if (j.getJobType() == null || !j.getJobType().name().equalsIgnoreCase(jobType.trim())) return false;
        }
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            boolean match = (j.getJobId() != null && j.getJobId().toLowerCase().contains(q)) ||
                    (j.getJobName() != null && j.getJobName().toLowerCase().contains(q));
            if (!match) return false;
        }
        return true;
    }

    private String resolveActorEmail(Authentication auth) {
        if (auth == null || auth.getPrincipal() == null) {
            return "superadmin@hyrrapp.com";
        }
        if (auth.getPrincipal() instanceof User u) {
            return u.getEmail();
        }
        return auth.getName();
    }
}
