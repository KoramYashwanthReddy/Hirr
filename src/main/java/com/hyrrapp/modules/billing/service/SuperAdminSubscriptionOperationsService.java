package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.superadmin.*;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Super Admin Subscription Operations Service interface.
 * Provides authorized, read-only investigation and auditable, controlled administrative actions.
 */
public interface SuperAdminSubscriptionOperationsService {

    /**
     * Retrieves aggregated operational KPI metrics across all subscriptions, transactions,
     * recovery cases, refunds, reconciliation discrepancies, webhooks, and background jobs.
     */
    SuperAdminOperationsOverviewDto getOperationsOverview();

    /**
     * Search and filter customer subscriptions with server-side pagination.
     */
    Page<SuperAdminSubscriptionSummaryDto> searchSubscriptions(
            String search,
            String status,
            String planCode,
            String subscriberType,
            Pageable pageable
    );

    /**
     * 360-degree operational investigation view for a specific subscription.
     */
    SuperAdminSubscriptionDetailDto getSubscriptionDetail(Long subscriptionId);

    /**
     * Search and explore payment transactions with sensitive data redaction.
     */
    Page<SuperAdminPaymentTransactionDto> searchPaymentTransactions(
            String search,
            String status,
            String provider,
            Long subscriptionId,
            Pageable pageable
    );

    /**
     * Search payment recovery (dunning) cases.
     */
    Page<SuperAdminRecoveryCaseDto> searchRecoveryCases(
            String search,
            String status,
            Pageable pageable
    );

    /**
     * Search refunds and reversals.
     */
    Page<RefundEntity> searchRefunds(
            String search,
            String status,
            Pageable pageable
    );

    /**
     * Search invoices and financial snapshots.
     */
    Page<InvoiceEntity> searchInvoices(
            String search,
            String status,
            Pageable pageable
    );

    /**
     * Search reconciliation discrepancy logs.
     */
    Page<SuperAdminReconciliationDto> searchReconciliationLogs(
            String search,
            String status,
            Pageable pageable
    );

    /**
     * Search and monitor webhook events.
     */
    Page<SuperAdminWebhookEventDto> searchWebhookEvents(
            String search,
            String status,
            String provider,
            Pageable pageable
    );

    /**
     * Search and monitor scheduled background jobs.
     */
    Page<SuperAdminBackgroundJobDto> searchBackgroundJobs(
            String search,
            String status,
            String jobType,
            Pageable pageable
    );

    /**
     * Executes an authorized, auditable sensitive administrative action.
     */
    SuperAdminAdminActionResultDto executeAdminAction(
            SuperAdminAdminActionRequest request,
            Authentication auth
    );
}
