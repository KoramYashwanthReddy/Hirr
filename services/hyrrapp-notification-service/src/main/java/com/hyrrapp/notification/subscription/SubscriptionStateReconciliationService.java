package com.hyrrapp.notification.subscription;

import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Module 29: Authoritative Subscription State Reconciliation Service.
 * Periodically and on-demand reconciles the local notification-side eligibility projection
 * against authoritative billing contracts. Resolves missed events, enforces version safety,
 * and preserves locally newer updates against stale billing responses.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionStateReconciliationService {

    private final CompanySubscriptionProjectionRepository projectionRepository;
    private final AuthoritativeBillingServiceClient billingClient;
    private final SubscriptionEntitlementClient entitlementClient;
    private final SubscriptionLifecycleEventProcessor eventProcessor;

    @Transactional
    public ReconciliationResult reconcileCompany(Long companyId, String trigger) {
        log.info("Triggering subscription state reconciliation for company {} via [{}]", companyId, trigger);
        return reconcileCompany(companyId);
    }

    @Transactional
    public ReconciliationResult reconcileCompany(Long companyId) {
        if (companyId == null) {
            return ReconciliationResult.failure(null, "Company ID cannot be null");
        }

        Optional<AuthoritativeSubscriptionDto> authOpt = billingClient.fetchSubscriptionStatus(companyId);
        if (authOpt.isEmpty()) {
            log.warn("Authoritative billing status unavailable for company {}. Preserving local projection.", companyId);
            Optional<CompanySubscriptionProjection> existing = projectionRepository.findByCompanyId(companyId);
            if (existing.isPresent()) {
                CompanySubscriptionProjection p = existing.get();
                p.setLastReconciledAt(LocalDateTime.now());
                p.setReconciliationStatus("BILLING_UNREACHABLE");
                projectionRepository.save(p);
            }
            return ReconciliationResult.failure(companyId, "Authoritative billing service unreachable");
        }

        AuthoritativeSubscriptionDto auth = authOpt.get();
        Optional<CompanySubscriptionProjection> existingOpt = projectionRepository.findByCompanyId(companyId);
        LocalDateTime now = LocalDateTime.now();

        if (existingOpt.isPresent()) {
            CompanySubscriptionProjection projection = existingOpt.get();

            // Version Fencing: If local applied version is newer than authoritative billing response version
            if (projection.getLastAppliedVersion() != null &&
                    auth.getVersion() != null &&
                    projection.getLastAppliedVersion() > auth.getVersion()) {
                log.info("Reconciliation skipped for company {}: local applied version ({}) is newer than billing response version ({})",
                        companyId, projection.getLastAppliedVersion(), auth.getVersion());
                projection.setLastReconciledAt(now);
                projection.setReconciliationStatus("LOCAL_AHEAD_OF_BILLING");
                projectionRepository.save(projection);
                return ReconciliationResult.skippedLocalNewer(companyId, projection.getLastAppliedVersion(), auth.getVersion());
            }

            // Check if already in sync
            boolean inSync = projection.getPlanCode().equalsIgnoreCase(auth.getPlanCode()) &&
                    projection.getStatus().equalsIgnoreCase(auth.getStatus()) &&
                    (auth.getVersion() == null || auth.getVersion().equals(projection.getLastAppliedVersion()));

            if (inSync) {
                projection.setLastReconciledAt(now);
                projection.setReconciliationStatus("IN_SYNC");
                projectionRepository.save(projection);
                return ReconciliationResult.inSync(companyId, auth.getPlanCode(), auth.getStatus(), projection.getLastAppliedVersion());
            }

            // Apply authoritative changes
            projection.setSubscriptionId(auth.getSubscriptionId());
            projection.setPlanCode(auth.getPlanCode());
            projection.setPlanVersion(auth.getPlanVersion() != null ? auth.getPlanVersion() : 1);
            projection.setStatus(auth.getStatus());
            projection.setSubscriptionActive(auth.isEntitled() || "ACTIVE".equalsIgnoreCase(auth.getStatus()));
            projection.setCurrentPeriodStart(auth.getCurrentPeriodStart());
            projection.setCurrentPeriodEnd(auth.getCurrentPeriodEnd());
            projection.setCancelEffectiveAt(auth.getCancelEffectiveAt());
            projection.setEntitledFeatures(eventProcessor.resolveEntitledFeaturesString(auth.getPlanCode()));
            if (auth.getVersion() != null) {
                projection.setLastAppliedVersion(auth.getVersion());
            }
            projection.setLastReconciledAt(now);
            projection.setReconciliationStatus("RECONCILED");

            projectionRepository.save(projection);
            log.info("Reconciled subscription projection for company {} [plan={}, status={}, version={}]",
                    companyId, projection.getPlanCode(), projection.getStatus(), projection.getLastAppliedVersion());
        } else {
            // Missing projection repaired by reconciliation
            CompanySubscriptionProjection newProjection = CompanySubscriptionProjection.builder()
                    .subscriptionId(auth.getSubscriptionId())
                    .companyId(companyId)
                    .planCode(auth.getPlanCode())
                    .planVersion(auth.getPlanVersion() != null ? auth.getPlanVersion() : 1)
                    .status(auth.getStatus())
                    .subscriptionActive(auth.isEntitled() || "ACTIVE".equalsIgnoreCase(auth.getStatus()))
                    .currentPeriodStart(auth.getCurrentPeriodStart())
                    .currentPeriodEnd(auth.getCurrentPeriodEnd())
                    .cancelEffectiveAt(auth.getCancelEffectiveAt())
                    .entitledFeatures(eventProcessor.resolveEntitledFeaturesString(auth.getPlanCode()))
                    .lastAppliedVersion(auth.getVersion() != null ? auth.getVersion() : 1L)
                    .lastReconciledAt(now)
                    .reconciliationStatus("RECONCILED")
                    .build();

            projectionRepository.save(newProjection);
            log.info("Created missing subscription projection for company {} via reconciliation [plan={}, status={}]",
                    companyId, newProjection.getPlanCode(), newProjection.getStatus());
        }

        // Invalidate in-memory entitlement cache
        if (entitlementClient != null) {
            entitlementClient.invalidateCache(companyId);
        }

        return ReconciliationResult.reconciled(companyId, auth.getPlanCode(), auth.getStatus(), auth.getVersion());
    }

    @Transactional
    public ReconciliationBatchSummary reconcileStaleProjections(int maxBatchSize) {
        return reconcileStaleProjections(maxBatchSize, 24);
    }

    @Transactional
    public ReconciliationBatchSummary reconcileStaleProjections(int maxBatchSize, int staleCutoffHours) {
        LocalDateTime startedAt = LocalDateTime.now();
        int safeHours = Math.max(staleCutoffHours, 1);
        LocalDateTime cutoff = startedAt.minusHours(safeHours);
        int limit = Math.min(Math.max(maxBatchSize, 1), 100);

        List<CompanySubscriptionProjection> candidates =
                projectionRepository.findByLastReconciledAtBeforeOrLastReconciledAtIsNull(
                        cutoff, PageRequest.of(0, limit));

        int reconciled = 0;
        int inSync = 0;
        int skipped = 0;
        int failed = 0;

        for (CompanySubscriptionProjection p : candidates) {
            try {
                ReconciliationResult res = reconcileCompany(p.getCompanyId());
                switch (res.getStatus()) {
                    case RECONCILED -> reconciled++;
                    case IN_SYNC -> inSync++;
                    case SKIPPED_LOCAL_NEWER -> skipped++;
                    case FAILED_AUTHORITATIVE_UNAVAILABLE, FAILED_INVALID_RESPONSE -> failed++;
                }
            } catch (Exception ex) {
                log.error("Error reconciling company {}: {}", p.getCompanyId(), ex.getMessage());
                failed++;
            }
        }

        LocalDateTime completedAt = LocalDateTime.now();
        log.info("Batch reconciliation completed in {} ms: inspected={}, reconciled={}, inSync={}, skipped={}, failed={}",
                java.time.Duration.between(startedAt, completedAt).toMillis(),
                candidates.size(), reconciled, inSync, skipped, failed);

        return ReconciliationBatchSummary.builder()
                .totalInspected(candidates.size())
                .reconciledCount(reconciled)
                .inSyncCount(inSync)
                .skippedCount(skipped)
                .failedCount(failed)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .build();
    }
}
