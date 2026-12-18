# Module 69 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/subscription-reconciliation-catalog.json`
```json
{
  "module": "69",
  "phase": "Phase 14 — Billing & Subscription Support",
  "name": "Subscription Entitlements, Plan Changes & Billing Reconciliation",
  "system": "Ultimate Enterprise Support System",
  "status": "IMPLEMENTED",
  "frozenRoadmapPosition": 69,
  "specification": {
    "coreCapabilities": [
      "Subscription entitlement inspection and feature quota evaluation",
      "Purchased-plan and effective subscription state determination",
      "Feature and usage limit verification without cache dependency",
      "Controlled subscription plan change request management (Upgrade, Downgrade, Lateral)",
      "Plan change eligibility, proration calculation verification, and lifecycle state tracking",
      "Billing-to-subscription consistency checks and multi-category discrepancy detection",
      "Scoped reconciliation execution (Inspection, Entitlement Refresh, Controlled Correction)",
      "Controlled remediation workflows with before-and-after verification",
      "Integration with Module 66 billing cases, Module 67 transaction investigation, and Module 68 financial approvals",
      "Strict separation of duties and Auditor Zero-Mutation Guard",
      "Complete immutable audit trail of plan change and reconciliation events"
    ],
    "discrepancyCategories": [
      "MISSING_ACTIVATION",
      "UNEXPECTED_ACTIVE_SUBSCRIPTION",
      "PAYMENT_STATUS_MISMATCH",
      "PLAN_CHANGE_MISMATCH",
      "ENTITLEMENT_MISMATCH",
      "REFUND_RELATED_MISMATCH",
      "BILLING_PERIOD_MISMATCH",
      "DUPLICATE_OPERATION",
      "PROVIDER_STATE_MISMATCH",
      "INSUFFICIENT_INFORMATION"
    ],
    "reconciliationModes": [
      "INSPECTION",
      "ENTITLEMENT_REFRESH",
      "CONTROLLED_CORRECTION"
    ],
    "reconciliationScopes": [
      "SUBSCRIPTION",
      "COMPANY",
      "BILLING_CASE",
      "GLOBAL"
    ],
    "planChangeTypes": [
      "UPGRADE",
      "DOWNGRADE",
      "LATERAL"
    ],
    "planChangeTimings": [
      "IMMEDIATE",
      "NEXT_BILLING_CYCLE",
      "SCHEDULED"
    ],
    "planChangeStatuses": [
      "REQUESTED",
      "UNDER_REVIEW",
      "AWAITING_APPROVAL",
      "AWAITING_PAYMENT",
      "APPLIED",
      "REJECTED",
      "CANCELLED",
      "FAILED"
    ],
    "discrepancyStatuses": [
      "DETECTED",
      "UNDER_INVESTIGATION",
      "REMEDIATED",
      "RESOLVED",
      "IGNORED"
    ],
    "security": {
      "separationOfDuties": true,
      "auditorZeroMutationGuard": true,
      "objectLevelAuthorization": true,
      "idempotencyEnforced": true,
      "financialApprovalBoundaryPreserved": true
    }
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V280_1__support_subscription_entitlements_plan_changes_and_billing_reconciliation.sql` (tables: support_plan_change_requests, support_subscription_reconciliations, support_subscription_discrepancies, support_subscription_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportPlanChangeRequestController.java`
  - Endpoints: /api/v1/support/billing/plan-changes/api/v1/support/billing/plan-changes, /api/v1/support/billing/plan-changes/preview, /api/v1/support/billing/plan-changes, /api/v1/support/billing/plan-changes/{id}, /api/v1/support/billing/plan-changes/{id}/approve, /api/v1/support/billing/plan-changes/{id}/reject, /api/v1/support/billing/plan-changes/{id}/cancel, /api/v1/support/billing/plan-changes/{id}/apply, /api/v1/support/billing/plan-changes/{id}/audit-events
  - Methods: previewPlanChange, createPlanChangeRequest, searchPlanChangeRequests, getPlanChangeRequestById, approvePlanChange, rejectPlanChange, cancelPlanChange, applyPlanChange, getPlanChangeAuditEvents
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportSubscriptionInspectionController.java`
  - Endpoints: /api/v1/support/billing/subscriptions/api/v1/support/billing/subscriptions, /api/v1/support/billing/subscriptions/{id}/inspection, /api/v1/support/billing/subscriptions/company/{companyId}/inspection, /api/v1/support/billing/subscriptions, /api/v1/support/billing/subscriptions/{id}/audit-events
  - Methods: inspectSubscription, inspectSubscriptionByCompany, listSubscriptions, getSubscriptionAuditEvents
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportSubscriptionReconciliationController.java`
  - Endpoints: /api/v1/support/billing/reconciliations/api/v1/support/billing/reconciliations, /api/v1/support/billing/reconciliations/run, /api/v1/support/billing/reconciliations, /api/v1/support/billing/reconciliations/{id}, /api/v1/support/billing/reconciliations/stats, /api/v1/support/billing/reconciliations/discrepancies, /api/v1/support/billing/reconciliations/discrepancies/{id}, /api/v1/support/billing/reconciliations/discrepancies/{id}/remediate, /api/v1/support/billing/reconciliations/{id}/audit-events
  - Methods: triggerReconciliation, searchReconciliations, getReconciliationById, getStats, searchDiscrepancies, getDiscrepancyById, remediateDiscrepancy, getReconciliationAuditEvents
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ApprovePlanChangeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/AssignBillingCaseRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingCaseEventResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingCaseResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingCaseStatsDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingCommunicationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingConsolidatedAuditDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingEscalationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingInvestigationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/BillingNoteResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CancelPlanChangeRequestDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CancelRefundRequestDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CaseResolutionResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateBillingCaseRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateBillingCommunicationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateBillingEscalationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateBillingInvestigationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateBillingNoteRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateInvestigationNoteRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreatePaymentDisputeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateRefundDisputeNoteRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateRefundInquiryRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateSupportPlanChangeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateSupportRefundRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateTransactionInvestigationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/DuplicateTransactionCandidateDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ExecuteRefundRequestDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/FeatureEntitlementDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/FinancialAmountSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/FinancialCaseOutcomesDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/InvestigationNoteResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/InvoiceInvestigationDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/InvoiceVerificationDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/IssuePaymentReceiptRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/OperationalCaseSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PaymentDisputeResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PaymentFailureDiagnosisDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PaymentInvestigationDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PaymentWebhookEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PlanChangePreviewResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PlanChangeRequestResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ReceiptVerificationDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundApprovalPolicyDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundApprovalResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundAuditEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundDisputeEvidenceDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundDisputeNoteDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundDisputeStatsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundEligibilityAssessmentDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundExecutionResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundInquiryResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundRequestResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RejectPlanChangeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RemediateDiscrepancyRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ReopenBillingCaseRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ReportExportRequestDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ReportFilterDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RequestReverificationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ResolutionPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ResolveBillingCaseRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ResolveBillingEscalationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ResolvePaymentDisputeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ResolveTransactionInvestigationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/ReviewRefundInquiryRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubmitCaseResolutionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubmitRefundApprovalRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubscriptionAuditEventDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubscriptionDiagnosticSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubscriptionDiscrepancyResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubscriptionInspectionResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubscriptionReconciliationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/SubscriptionReconciliationStatsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransactionDetailResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransactionInvestigationEventResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransactionInvestigationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransactionInvestigationStatsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransactionRelationshipsDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransactionStatusVerificationDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TransitionBillingCaseRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/TriggerReconciliationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/UpdatePaymentDisputeRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/UpdateTransactionInvestigationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/VerificationCheckDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportPlanChangeRequestEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportSubscriptionAuditEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportSubscriptionDiscrepancyEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportSubscriptionReconciliationEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/BillingPaymentReceiptRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingCaseEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingCaseRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingCommunicationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingConsolidatedAuditRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingEscalationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingInternalNoteRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingInvestigationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingRefundInquiryRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportCaseVerificationCheckRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportCaseVerificationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportPaymentDisputeRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportPlanChangeRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundApprovalPolicyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundApprovalRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundDisputeEvidenceRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundDisputeNoteRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportSubscriptionAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportSubscriptionDiscrepancyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportSubscriptionReconciliationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportTransactionInvestigationEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportTransactionInvestigationNoteRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportTransactionInvestigationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportPlanChangeRequestServiceImpl.java`
  - Methods: previewPlanChange, createPlanChangeRequest, approvePlanChange, rejectPlanChange, cancelPlanChange, applyPlanChange, getPlanChangeRequestById, searchPlanChangeRequests
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportSubscriptionInspectionServiceImpl.java`
  - Methods: inspectSubscription, inspectSubscriptionByCompany, listSubscriptions
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportSubscriptionReconciliationServiceImpl.java`
  - Methods: triggerReconciliation, remediateDiscrepancy, getReconciliationById, searchReconciliations, getDiscrepancyById, searchDiscrepancies, getStats
