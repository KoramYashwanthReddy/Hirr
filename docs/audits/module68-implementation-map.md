# Module 68 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/refund-dispute-approval-catalog.json`
```json
{
  "module": "68",
  "phase": "Phase 14 — Billing & Subscription Support",
  "name": "Refund Requests, Disputes & Authorized Financial Approval Workflows",
  "system": "Ultimate Enterprise Support System",
  "status": "IMPLEMENTED",
  "frozenRoadmapPosition": 68,
  "specification": {
    "coreCapabilities": [
      "Refund request creation, validation, and lifecycle management",
      "Refund eligibility evaluation using authoritative transaction and balance data",
      "Accidental and malicious duplicate refund request prevention",
      "Payment dispute case management, evidence collection, and categorization",
      "Configurable tiered financial approval policies with multi-level approvals",
      "Strict backend separation of duties preventing self-approval and unauthorized bypass",
      "Authorized refund execution integration through RefundOrchestrationService",
      "Execution tracking across requested, approved, submitted, succeeded, and failed states",
      "Controlled refund cancellation before execution and documented rejection workflows",
      "Auditor Zero-Mutation Guard protecting financial ledger and approval state",
      "Integration with Module 66 billing cases and Module 67 transaction investigation",
      "Complete immutable audit logging of financial decisions and execution events"
    ],
    "refundCategories": [
      "DUPLICATE_PAYMENT",
      "ACCIDENTAL_UPGRADE",
      "INCORRECT_BILLING_AMOUNT",
      "SERVICE_ACTIVATION_FAILURE",
      "SUBSCRIPTION_CANCELLATION",
      "UNAUTHORIZED_CHARGE",
      "BILLING_PROCESSING_ERROR",
      "INCORRECT_INVOICE_PAYMENT",
      "GOODWILL_GESTURE",
      "OTHER"
    ],
    "disputeCategories": [
      "CHARGE_UNRECOGNIZED",
      "INCORRECT_AMOUNT",
      "DUPLICATE_CHARGE",
      "SERVICE_NOT_RENDERED",
      "CANCELLATION_REFUND_DENIED",
      "SUBSCRIPTION_MISMATCH",
      "GATEWAY_CHARGEBACK",
      "FRAUD_ALLEGATION",
      "OTHER_DISPUTE"
    ],
    "refundStatuses": [
      "SUBMITTED",
      "UNDER_INVESTIGATION",
      "AWAITING_APPROVAL",
      "APPROVED",
      "REJECTED",
      "EXECUTION_PENDING",
      "SUBMITTED_TO_GATEWAY",
      "SUCCEEDED",
      "FAILED",
      "CANCELLED"
    ],
    "disputeStatuses": [
      "OPEN",
      "UNDER_INVESTIGATION",
      "AWAITING_CUSTOMER_INFO",
      "AWAITING_PROVIDER_INFO",
      "AWAITING_FINANCIAL_APPROVAL",
      "ESCALATED",
      "RESOLVED",
      "CLOSED"
    ],
    "approvalDecisions": [
      "APPROVED",
      "REJECTED",
      "MORE_INFO_REQUESTED",
      "ESCALATED"
    ],
    "approvalTiers": [
      {
        "policyCode": "POL-REFUND-TIER-1",
        "name": "Standard Refund Policy (Up to $100 / 5,000 INR)",
        "maxAmount": 100,
        "requiredLevels": 1,
        "requiredRole": "ROLE_BILLING_SUPPORT_SPECIALIST"
      },
      {
        "policyCode": "POL-REFUND-TIER-2",
        "name": "Manager Review Policy ($100.01 to $1,000 / 50,000 INR)",
        "maxAmount": 1000,
        "requiredLevels": 2,
        "requiredRole": "ROLE_SUPPORT_MANAGER"
      },
      {
        "policyCode": "POL-REFUND-TIER-3",
        "name": "Executive Financial Authority Policy (Above $1,000)",
        "maxAmount": null,
        "requiredLevels": 3,
        "requiredRole": "ROLE_SUPPORT_ADMIN"
      }
    ],
    "security": {
      "separationOfDuties": true,
      "auditorZeroMutationGuard": true,
      "pciDssCardMasking": true,
      "idempotencyEnforced": true,
      "objectLevelAuthorization": true
    }
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V279_1__support_refund_requests_disputes_and_authorized_financial_approvals.sql` (tables: support_refund_approval_policies, support_refund_requests, support_refund_approvals, support_payment_disputes, support_refund_dispute_evidence, support_refund_dispute_notes, support_refund_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportPaymentDisputeController.java`
  - Endpoints: /api/v1/support/billing/disputes/api/v1/support/billing/disputes, /api/v1/support/billing/disputes, /api/v1/support/billing/disputes/{id}, /api/v1/support/billing/disputes/reference/{reference}, /api/v1/support/billing/disputes/{id}/resolve, /api/v1/support/billing/disputes/{id}/evidence, /api/v1/support/billing/disputes/{id}/notes, /api/v1/support/billing/disputes/{id}/audit-events
  - Methods: createDispute, searchDisputes, getDisputeById, getDisputeByReference, updateDispute, resolveDispute, addEvidence, getDisputeEvidence, addNote, getDisputeNotes, getDisputeAuditEvents
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportRefundApprovalController.java`
  - Endpoints: /api/v1/support/billing/refund-approvals/api/v1/support/billing/refund-approvals, /api/v1/support/billing/refund-approvals/{refundRequestId}, /api/v1/support/billing/refund-approvals/policies
  - Methods: submitApproval, getApprovalsForRequest, getApprovalPolicies
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportRefundExecutionController.java`
  - Endpoints: /api/v1/support/billing/refund-executions/api/v1/support/billing/refund-executions, /api/v1/support/billing/refund-executions/{refundRequestId}
  - Methods: executeRefund
- `src/main/java/com/hyrrapp/modules/support/billing/controller/SupportRefundRequestController.java`
  - Endpoints: /api/v1/support/billing/refund-requests/api/v1/support/billing/refund-requests, /api/v1/support/billing/refund-requests, /api/v1/support/billing/refund-requests/stats, /api/v1/support/billing/refund-requests/{id}, /api/v1/support/billing/refund-requests/reference/{reference}, /api/v1/support/billing/refund-requests/eligibility/{transactionId}, /api/v1/support/billing/refund-requests/{id}/cancel, /api/v1/support/billing/refund-requests/{id}/audit-events
  - Methods: createRefundRequest, searchRefundRequests, getStats, getRefundRequestById, getRefundRequestByReference, assessEligibility, cancelRefundRequest, getRefundAuditEvents
- `src/main/java/com/hyrrapp/modules/support/billing/dto/CreateSupportRefundRequest.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/PaymentDisputeResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundEligibilityAssessmentDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundExecutionResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/billing/dto/RefundRequestResponse.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportPaymentDisputeEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundApprovalEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundApprovalPolicyEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundAuditEventEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundDisputeEvidenceEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundDisputeNoteEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundRequestEntity.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportPaymentDisputeRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundApprovalRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/support/billing/sanitizer/BillingSecretSanitizer.java`
  - Constants: CARD_NUMBER_PATTERN = Pattern.compile(
            "\\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|3(?:0[0-5]|[68][0-9])[0-9]{11}|6(?:011|5[0-9]{2})[0-9]{12}|(?:2131|1800|35\\d{3})\\d{11}|\\d{4}[ -]?\\d{4}[ -]?\\d{4}[ -]?\\d{4})\\b"
    ); CVV_PATTERN = Pattern.compile(
            "(?i)\\b(?:cvv|cvc|cid|security[ _-]?code)\\s*[:=]?\\s*([0-9]{3,4})\\b"
    ); BEARER_PATTERN = Pattern.compile(
            "Bearer\\s+[A-Za-z0-9\\-_=]+\\.[A-Za-z0-9\\-_=]+\\.?[A-Za-z0-9\\-_.+/=]*",
            Pattern.CASE_INSENSITIVE
    ); RAW_JWT_PATTERN = Pattern.compile(
            "eyJ[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_+/=]*"
    ); BEARER_HEADER_PATTERN = Pattern.compile(
            "(?i)(Authorization\\s*:\\s*Bearer\\s+)[^\\r\\n,; BASIC_HEADER_PATTERN = Pattern.compile(
            "(?i)(Authorization\\s*:\\s*Basic\\s+)[^\\r\\n,; COOKIE_HEADER_PATTERN = Pattern.compile(
            "(?i)((?:Set-Cookie|Cookie)\\s*:\\s*)[^\\r\\n; API_KEY_HEADER_PATTERN = Pattern.compile(
            "(?i)(X-API-Key\\s*:\\s*)[^\\r\\n,; JSON_CREDENTIAL_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|client_secret|secret|accessToken|refreshToken|api_key|apiKey|token)\"?\\s*[:=]\\s*\")[^\"]+(\")"
    )
  - Methods: sanitize, maskCardNumber, sanitizeCsvField
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportPaymentDisputeServiceImpl.java`
  - Methods: createDispute, getDisputeById, getDisputeByReference, searchDisputes, updateDispute, resolveDispute, addEvidence, getDisputeEvidence, addNote, getDisputeNotes
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundApprovalServiceImpl.java`
  - Methods: submitApproval, getApprovalsForRequest, getApprovalPolicies
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundAuditServiceImpl.java`
  - Methods: logRefundEvent, getRefundAuditEvents, getDisputeAuditEvents
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundExecutionServiceImpl.java`
  - Methods: executeRefund
- `src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundRequestServiceImpl.java`
  - Constants: TERMINAL_STATUSES = List.of("REJECTED", "CANCELLED", "SUCCEEDED", "FAILED")
  - Methods: createRefundRequest, getRefundRequestById, getRefundRequestByReference, searchRefundRequests, assessEligibility, cancelRefundRequest, getStats
