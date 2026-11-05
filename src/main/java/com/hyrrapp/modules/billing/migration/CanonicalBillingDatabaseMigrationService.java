package com.hyrrapp.modules.billing.migration;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationAuditEntity;
import com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationAuditRepository;
import com.hyrrapp.modules.billing.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CanonicalBillingDatabaseMigrationService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final RefundRepository refundRepository;
    private final SubscriptionReconciliationAuditRepository reconciliationAuditRepository;

    @Transactional(readOnly = true)
    public BillingMigrationAuditReportDto auditPreMigrationIntegrity() {
        log.info("[CanonicalBillingMigration] Executing pre-flight schema and data integrity audit...");

        List<SubscriptionEntity> allSubscriptions = subscriptionRepository.findAll();
        List<PaymentTransactionEntity> allTransactions = transactionRepository.findAll();
        List<InvoiceEntity> allInvoices = invoiceRepository.findAll();
        List<RefundEntity> allRefunds = refundRepository.findAll();
        List<SubscriptionPlanEntity> allPlans = planRepository.findAll();

        Set<Long> existingPlanIds = new HashSet<>();
        for (SubscriptionPlanEntity p : allPlans) {
            existingPlanIds.add(p.getId());
        }

        List<Long> duplicateCompanyIds = subscriptionRepository.findCompanyIdsWithDuplicateActiveSubscriptions();
        List<Long> duplicateUserIds = subscriptionRepository.findUserIdsWithDuplicateActiveSubscriptions();
        List<String> duplicateProviderPaymentIds = transactionRepository.findDuplicateProviderPaymentIds();
        List<String> duplicateIdempotencyKeys = transactionRepository.findDuplicateIdempotencyKeys();
        List<String> duplicateProviderRefundIds = refundRepository.findDuplicateProviderRefundIds();

        long orphanedPlansCount = allSubscriptions.stream()
                .filter(s -> s.getPlanId() == null || !existingPlanIds.contains(s.getPlanId()))
                .count();

        long violatingSubPriceCount = allSubscriptions.stream()
                .filter(s -> s.getCurrentPrice() == null || s.getCurrentPrice().compareTo(BigDecimal.ZERO) < 0)
                .count();

        long violatingTxAmountCount = allTransactions.stream()
                .filter(t -> t.getAmount() == null || t.getAmount().compareTo(BigDecimal.ZERO) < 0)
                .count();

        long violatingInvoiceAmountCount = allInvoices.stream()
                .filter(i -> (i.getTotalAmount() != null && i.getTotalAmount().compareTo(BigDecimal.ZERO) < 0)
                        || (i.getSubtotal() != null && i.getSubtotal().compareTo(BigDecimal.ZERO) < 0)
                        || (i.getAmountPaid() != null && i.getAmountPaid().compareTo(BigDecimal.ZERO) < 0)
                        || (i.getAmountDue() != null && i.getAmountDue().compareTo(BigDecimal.ZERO) < 0))
                .count();

        return BillingMigrationAuditReportDto.builder()
                .totalSubscriptionsAnalyzed(allSubscriptions.size())
                .totalTransactionsAnalyzed(allTransactions.size())
                .totalInvoicesAnalyzed(allInvoices.size())
                .totalRefundsAnalyzed(allRefunds.size())
                .totalPlansAnalyzed(allPlans.size())
                .duplicateActiveCompanySubscriptionCount(duplicateCompanyIds.size())
                .duplicateActiveUserSubscriptionCount(duplicateUserIds.size())
                .duplicateProviderPaymentIdCount(duplicateProviderPaymentIds.size())
                .duplicateIdempotencyKeyCount(duplicateIdempotencyKeys.size())
                .duplicateProviderRefundIdCount(duplicateProviderRefundIds.size())
                .orphanedPlanSubscriptionCount(orphanedPlansCount)
                .violatingSubscriptionPriceCount(violatingSubPriceCount)
                .violatingTransactionAmountCount(violatingTxAmountCount)
                .violatingInvoiceAmountCount(violatingInvoiceAmountCount)
                .companyIdsWithDuplicates(duplicateCompanyIds)
                .userIdsWithDuplicates(duplicateUserIds)
                .duplicateProviderPaymentIds(duplicateProviderPaymentIds)
                .duplicateIdempotencyKeys(duplicateIdempotencyKeys)
                .build();
    }

    @Transactional
    public BillingMigrationReconciliationResultDto reconcileDatabaseSafely(String actor) {
        log.info("[CanonicalBillingMigration] Initiating safe non-destructive reconciliation by actor={}", actor);

        int canonicalPlansEnsured = ensureCanonicalPlansExist();
        int orphanedPlansReconciled = reconcileOrphanedPlanSubscriptions();
        int companySubsReconciled = 0;
        int userSubsReconciled = 0;
        List<Long> supersededSubIds = new ArrayList<>();

        // Reconcile duplicate active subscriptions for companies
        List<Long> duplicateCompanyIds = subscriptionRepository.findCompanyIdsWithDuplicateActiveSubscriptions();
        for (Long companyId : duplicateCompanyIds) {
            List<SubscriptionEntity> activeSubs = subscriptionRepository.findActiveSubscriptionsByCompanyId(companyId);
            if (activeSubs.size() > 1) {
                // The first sub is canonical (most recent / highest id)
                SubscriptionEntity canonicalSub = activeSubs.get(0);
                for (int i = 1; i < activeSubs.size(); i++) {
                    SubscriptionEntity duplicate = activeSubs.get(i);
                    SubscriptionStatus prevStatus = duplicate.getStatus();
                    duplicate.setStatus(SubscriptionStatus.CANCELED);
                    duplicate.setCancellationReason("SUPERSEDED_BY_CANONICAL_SUBSCRIPTION");
                    duplicate.setCanceledAt(LocalDateTime.now());
                    duplicate.setUpdatedAt(LocalDateTime.now());
                    subscriptionRepository.save(duplicate);
                    supersededSubIds.add(duplicate.getId());
                    companySubsReconciled++;

                    // Log audit
                    reconciliationAuditRepository.save(SubscriptionReconciliationAuditEntity.builder()
                            .companyId(companyId)
                            .subscriptionId(duplicate.getId())
                            .previousStatus(prevStatus)
                            .reconciledStatus(SubscriptionStatus.CANCELED)
                            .discrepancyType("DUPLICATE_ACTIVE_SUBSCRIPTION")
                            .actionTaken("CANCELED_SUPERSEDED_DUPLICATE")
                            .discrepancyDetails("Superseded by canonical active subscription ID=" + canonicalSub.getId())
                            .actor(actor != null ? actor : "CANONICAL_MIGRATION_ENGINE")
                            .correlationId(UUID.randomUUID().toString())
                            .reconciledAt(LocalDateTime.now())
                            .build());
                }
            }
        }

        // Reconcile duplicate active subscriptions for individual users
        List<Long> duplicateUserIds = subscriptionRepository.findUserIdsWithDuplicateActiveSubscriptions();
        for (Long userId : duplicateUserIds) {
            List<SubscriptionEntity> activeSubs = subscriptionRepository.findActiveSubscriptionsByUserId(userId);
            if (activeSubs.size() > 1) {
                SubscriptionEntity canonicalSub = activeSubs.get(0);
                for (int i = 1; i < activeSubs.size(); i++) {
                    SubscriptionEntity duplicate = activeSubs.get(i);
                    SubscriptionStatus prevStatus = duplicate.getStatus();
                    duplicate.setStatus(SubscriptionStatus.CANCELED);
                    duplicate.setCancellationReason("SUPERSEDED_BY_CANONICAL_SUBSCRIPTION");
                    duplicate.setCanceledAt(LocalDateTime.now());
                    duplicate.setUpdatedAt(LocalDateTime.now());
                    subscriptionRepository.save(duplicate);
                    supersededSubIds.add(duplicate.getId());
                    userSubsReconciled++;

                    Long companyOrPlaceholder = duplicate.getCompanyId() != null ? duplicate.getCompanyId() : 0L;
                    reconciliationAuditRepository.save(SubscriptionReconciliationAuditEntity.builder()
                            .companyId(companyOrPlaceholder)
                            .subscriptionId(duplicate.getId())
                            .previousStatus(prevStatus)
                            .reconciledStatus(SubscriptionStatus.CANCELED)
                            .discrepancyType("DUPLICATE_ACTIVE_USER_SUBSCRIPTION")
                            .actionTaken("CANCELED_SUPERSEDED_DUPLICATE")
                            .discrepancyDetails("User ID=" + userId + " superseded by canonical active subscription ID=" + canonicalSub.getId())
                            .actor(actor != null ? actor : "CANONICAL_MIGRATION_ENGINE")
                            .correlationId(UUID.randomUUID().toString())
                            .reconciledAt(LocalDateTime.now())
                            .build());
                }
            }
        }

        // Disambiguate duplicate provider payment IDs safely
        int txDisambiguated = 0;
        List<String> duplicatePaymentIds = transactionRepository.findDuplicateProviderPaymentIds();
        for (String pid : duplicatePaymentIds) {
            List<PaymentTransactionEntity> txs = transactionRepository.findByProviderPaymentIdOrderByCreatedAtDesc(pid);
            if (txs.size() > 1) {
                for (int i = 1; i < txs.size(); i++) {
                    PaymentTransactionEntity dupTx = txs.get(i);
                    dupTx.setProviderPaymentId(dupTx.getProviderPaymentId() + "_dup_" + dupTx.getId());
                    dupTx.setUpdatedAt(LocalDateTime.now());
                    transactionRepository.save(dupTx);
                    txDisambiguated++;
                }
            }
        }

        // Disambiguate duplicate provider refund IDs safely
        int refundsDisambiguated = 0;
        List<String> duplicateRefundIds = refundRepository.findDuplicateProviderRefundIds();
        for (String rid : duplicateRefundIds) {
            List<RefundEntity> refs = refundRepository.findByProviderRefundIdOrderByCreatedAtDesc(rid);
            if (refs.size() > 1) {
                for (int i = 1; i < refs.size(); i++) {
                    RefundEntity dupRef = refs.get(i);
                    dupRef.setProviderRefundId(dupRef.getProviderRefundId() + "_dup_" + dupRef.getId());
                    refundRepository.save(dupRef);
                    refundsDisambiguated++;
                }
            }
        }

        log.info("[CanonicalBillingMigration] Safe reconciliation complete. CanonicalPlans={}, CompanySubs={}, UserSubs={}, TxDisambiguated={}, RefundsDisambiguated={}, Deleted=0",
                canonicalPlansEnsured, companySubsReconciled, userSubsReconciled, txDisambiguated, refundsDisambiguated);

        return BillingMigrationReconciliationResultDto.builder()
                .canonicalPlansEnsured(canonicalPlansEnsured)
                .companySubscriptionsReconciled(companySubsReconciled)
                .userSubscriptionsReconciled(userSubsReconciled)
                .transactionsDisambiguated(txDisambiguated)
                .refundsDisambiguated(refundsDisambiguated)
                .orphanedPlansReconciled(orphanedPlansReconciled)
                .deletedRecordsCount(0)
                .supersededSubscriptionIds(supersededSubIds)
                .actor(actor != null ? actor : "CANONICAL_MIGRATION_ENGINE")
                .reconciledAt(LocalDateTime.now())
                .status("SUCCESS")
                .build();
    }

    private int ensureCanonicalPlansExist() {
        int created = 0;
        if (planRepository.findByCode("FREE").isEmpty()) {
            planRepository.save(SubscriptionPlanEntity.builder()
                    .name("Free Plan")
                    .code("FREE")
                    .description("Authoritative Free Tier Plan")
                    .audience(PlanAudience.COMPANY)
                    .billingInterval(BillingInterval.MONTHLY)
                    .price(new BigDecimal("1.00"))
                    .currency("INR")
                    .trialPeriodDays(0)
                    .status(PlanStatus.ACTIVE)
                    .displayOrder(1)
                    .build());
            created++;
        }
        if (planRepository.findByCode("PREMIUM").isEmpty()) {
            planRepository.save(SubscriptionPlanEntity.builder()
                    .name("Premium Plan")
                    .code("PREMIUM")
                    .description("Authoritative Premium Tier Plan")
                    .audience(PlanAudience.COMPANY)
                    .billingInterval(BillingInterval.MONTHLY)
                    .price(new BigDecimal("5.00"))
                    .currency("INR")
                    .trialPeriodDays(0)
                    .status(PlanStatus.ACTIVE)
                    .displayOrder(2)
                    .build());
            created++;
        }
        if (planRepository.findByCode("PRO").isEmpty()) {
            planRepository.save(SubscriptionPlanEntity.builder()
                    .name("Pro Enterprise Plan")
                    .code("PRO")
                    .description("Authoritative Pro Tier Plan")
                    .audience(PlanAudience.COMPANY)
                    .billingInterval(BillingInterval.MONTHLY)
                    .price(new BigDecimal("15.00"))
                    .currency("INR")
                    .trialPeriodDays(0)
                    .status(PlanStatus.ACTIVE)
                    .displayOrder(3)
                    .build());
            created++;
        }
        return created;
    }

    private int reconcileOrphanedPlanSubscriptions() {
        Optional<SubscriptionPlanEntity> freePlanOpt = planRepository.findByCode("FREE");
        if (freePlanOpt.isEmpty()) {
            return 0;
        }
        Long defaultPlanId = freePlanOpt.get().getId();
        Set<Long> validPlanIds = new HashSet<>();
        planRepository.findAll().forEach(p -> validPlanIds.add(p.getId()));

        int reconciled = 0;
        List<SubscriptionEntity> subs = subscriptionRepository.findAll();
        for (SubscriptionEntity s : subs) {
            if (s.getPlanId() == null || !validPlanIds.contains(s.getPlanId())) {
                s.setPlanId(defaultPlanId);
                s.setUpdatedAt(LocalDateTime.now());
                subscriptionRepository.save(s);
                reconciled++;
            }
        }
        return reconciled;
    }
}

