package com.hyrrapp.modules.billing.diagnostics;

import com.hyrrapp.modules.billing.diagnostics.dto.*;
import com.hyrrapp.modules.billing.usage.dto.UsageReconciliationLogDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Module 60 — Centralized Subscription Usage, Limits & Entitlement Diagnostics Service.
 * Provides system-wide health evaluation, plan-level telemetry, account-level live audits,
 * and authoritative non-destructive usage reconciliation.
 */
public interface SubscriptionDiagnosticsService {

    /**
     * Aggregates comprehensive system health, plan distributions, version status,
     * quota metrics, and final production certification decision ("GO").
     */
    SystemDiagnosticsOverviewDto getSystemOverview();

    /**
     * Analyzes plan-level configuration, effective version details, enabled capabilities,
     * configured quotas, and active subscriber distribution.
     */
    PlanDiagnosticsDto getPlanDiagnostics(Long planId);

    /**
     * Conducts deep-dive account diagnosis comparing authoritative live DB usage against
     * plan limits, checking reconciliation status, and inspecting recent evaluation audits.
     */
    AccountDiagnosticsDto getAccountDiagnostics(Long billingAccountId);

    /**
     * Safely reconciles an individual account's usage metrics against authoritative database tables.
     */
    UsageReconciliationResultDto reconcileAccountUsage(Long billingAccountId, String actor);

    /**
     * Safely executes non-destructive usage reconciliation across all active platform billing accounts.
     */
    UsageReconciliationResultDto reconcileAllActiveAccounts(String actor);

    /**
     * Retrieves recent usage reconciliation logs.
     */
    Page<UsageReconciliationLogDto> getReconciliationLogs(Pageable pageable);
}

