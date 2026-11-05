# Module 30 — Notification Eligibility and Entitlement Mapping

## 1. Overview

HirrApp's notification architecture (established in Modules 23–25) supports multi-channel dispatch (Email, In-App Inbox, Server-Sent Events, Web Push, and SMS). Module 30 establishes the deterministic rules governing which notification events are eligible for delivery based on the recipient's organization subscription status, the notification classification, and tenant-level policy overrides.

---

## 2. Notification Classifications

All platform notifications are categorized into three distinct operational classifications:

| Classification | Description | Subscription Dependency | Override Permitted? | Typical Notification Types |
| :--- | :--- | :--- | :--- | :--- |
| **ESSENTIAL** | System-critical, transactional, security, legal, authentication, and billing communications. | **Bypasses Subscription** (Always eligible). | **No** (Cannot be suppressed by company policy or user quiet hours). | `PASSWORD_RESET`, `EMAIL_VERIFICATION`, `TWO_FACTOR_AUTH`, `SECURITY_ALERT`, `COMPANY_REGISTRATION`, `INVITATION_RECEIVED`, `SUBSCRIPTION_RECEIPT`, `PAYMENT_FAILED_NOTICE`, `ACCOUNT_SUSPENDED`. |
| **RECRUITMENT_CORE** | Notifications generated during candidate hiring workflows that depend directly on canonical recruitment capabilities. | **Requires Active Subscription & Entitled Feature**. | **Yes** (Company can suppress; user can mute via quiet hours/preferences). | `APPLICATION_RECEIVED`, `INTERVIEW_SCHEDULED`, `SCORECARD_SUBMITTED`, `HIRING_DECISION_UPDATED`, `OFFER_GENERATED`, `CANDIDATE_MESSAGE_RECEIVED`, `ANALYTICS_REPORT_READY`. |
| **MARKETING / DIGEST** | Periodic digest summaries, onboarding tips, or non-urgent platform updates. | **Requires Active Subscription**. | **Yes** (Requires explicit user consent; can be silenced at company or user level). | `WEEKLY_HIRING_DIGEST`, `MONTHLY_SUMMARY`, `PRODUCT_UPDATE`. |

---

## 3. Canonical Feature Mapping Matrix

When a non-essential notification is evaluated, the policy engine maps the incoming notification type to its underlying canonical recruitment capability. If the organization does not have an active subscription or lacks the mapped feature entitlement, the notification is immediately suppressed.

```mermaid
flowchart LR
    subgraph NotificationEvents ["Notification Event Types"]
        N1[APPLICATION_RECEIVED]
        N2[CANDIDATE_SCREENED]
        N3[INTERVIEW_SCHEDULED]
        N4[SCORECARD_SUBMITTED]
        N5[HIRING_DECISION_UPDATED]
        N6[OFFER_GENERATED]
        N7[CANDIDATE_MESSAGE_RECEIVED]
        N8[ANALYTICS_REPORT_READY]
    end

    subgraph CanonicalFeatures ["Canonical Recruitment Capabilities (M28)"]
        F1[APPLICATION_PIPELINE]
        F2[ADVANCED_SCREENING]
        F3[INTERVIEW_SCHEDULING]
        F4[INTERVIEW_EVALUATION_SCORECARDS]
        F5[HIRING_DECISION_WORKFLOW]
        F6[OFFER_MANAGEMENT]
        F7[CANDIDATE_RECRUITER_MESSAGING]
        F8[RECRUITMENT_ANALYTICS]
    end

    N1 --> F1
    N2 --> F2
    N3 --> F3
    N4 --> F4
    N5 --> F5
    N6 --> F6
    N7 --> F7
    N8 --> F8
```

### Detailed Mapping Table

| Notification Type | Mapped Canonical Feature | Plan Tiers Permitted | Behavior When Subscription Lapses / Feature Missing |
| :--- | :--- | :--- | :--- |
| `APPLICATION_RECEIVED` | `APPLICATION_PIPELINE` | Starter, Professional, Enterprise | Denied: `DENIED_SUBSCRIPTION_INACTIVE` or `DENIED_FEATURE_NOT_ENTITLED`. Notification suppressed; no email or push dispatched. |
| `CANDIDATE_SCREENED` | `ADVANCED_SCREENING` | Professional, Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Screening notification suppressed. |
| `INTERVIEW_SCHEDULED` | `INTERVIEW_SCHEDULING` | Starter, Professional, Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Calendar invites & alerts suppressed. |
| `SCORECARD_SUBMITTED` | `INTERVIEW_EVALUATION_SCORECARDS` | Professional, Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Scorecard alerts suppressed. |
| `HIRING_DECISION_UPDATED` | `HIRING_DECISION_WORKFLOW` | Professional, Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Decision notifications suppressed. |
| `OFFER_GENERATED` | `OFFER_MANAGEMENT` | Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Offer alerts suppressed. |
| `CANDIDATE_MESSAGE_RECEIVED` | `CANDIDATE_RECRUITER_MESSAGING` | Starter, Professional, Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Direct messaging notifications suppressed. |
| `ANALYTICS_REPORT_READY` | `RECRUITMENT_ANALYTICS` | Professional, Enterprise | Denied: `DENIED_FEATURE_NOT_ENTITLED`. Scheduled metric reports suppressed. |

---

## 4. Evaluation Logic Implementation

The eligibility evaluation for notifications is implemented in `SubscriptionAwarePolicyServiceImpl.evaluateNotificationEligibility()`:

```java
// 1. Check Tier 1: Essential bypass
if (isEssentialNotification(request.getNotificationType())) {
    return PolicyEvaluationResult.builder()
            .permitted(true)
            .outcome(PolicyDecisionOutcome.PERMITTED)
            .reason("Essential system/transactional notification bypasses subscription checks")
            .evaluatedAt(Instant.now())
            .build();
}

// 2. Map notification type to CanonicalRecruitmentFeature
String mappedFeature = resolveMappedFeature(request.getNotificationType());

// 3. Evaluate canonical entitlement via M28 evaluation engine
EntitlementEvaluationResult entitlement = entitlementEvaluationService
        .evaluateEntitlement(request.getCompanyId(), mappedFeature);

if (!entitlement.isEntitled()) {
    PolicyDecisionOutcome outcome = entitlement.isSubscriptionActive() 
            ? PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED 
            : PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE;
    return PolicyEvaluationResult.builder()
            .permitted(false)
            .outcome(outcome)
            .reason(entitlement.getReason())
            .evaluatedAt(Instant.now())
            .build();
}

// 4. Verify User Consent (Tier 3)
if (request.getUserId() != null && !isUserConsented(request.getUserId(), request.getNotificationType())) {
    return PolicyEvaluationResult.builder()
            .permitted(false)
            .outcome(PolicyDecisionOutcome.DENIED_USER_CONSENT)
            .reason("User has opted out or withheld consent for this notification category")
            .evaluatedAt(Instant.now())
            .build();
}

// 5. Evaluate Company Policy Override (Tier 4)
Optional<CompanyPolicyOverrideEntity> override = companyPolicyOverrideRepository
        .findByCompanyIdAndFeatureKeyAndPolicyCategory(
                request.getCompanyId(), 
                mappedFeature, 
                PolicyCategory.NOTIFICATION_ELIGIBILITY);

if (override.isPresent() && Boolean.FALSE.equals(override.get().getEnabled())) {
    return PolicyEvaluationResult.builder()
            .permitted(false)
            .outcome(PolicyDecisionOutcome.DENIED_COMPANY_OVERRIDE)
            .reason("Company administrative policy has suppressed notifications for feature: " + mappedFeature)
            .evaluatedAt(Instant.now())
            .build();
}

// 6. User Quiet Hours & Suppression (Tier 5)
if (request.getUserId() != null && isInQuietHours(request.getUserId())) {
    return PolicyEvaluationResult.builder()
            .permitted(false)
            .outcome(PolicyDecisionOutcome.DENIED_SUPPRESSION)
            .reason("Notification suppressed due to recipient quiet hours schedule")
            .evaluatedAt(Instant.now())
            .build();
}

return PolicyEvaluationResult.builder()
        .permitted(true)
        .outcome(PolicyDecisionOutcome.PERMITTED)
        .reason("Notification is fully entitled, consented, and eligible for delivery")
        .evaluatedAt(Instant.now())
        .build();
```

---

## 5. Verification Scenarios & Edge Cases

1. **Subscription Status in Grace Period (`PAST_DUE`)**:
   - Non-essential recruitment notifications: Denied (`DENIED_SUBSCRIPTION_INACTIVE`).
   - Payment reminder and retry notices: Permitted (Essential).
2. **Feature Missing from Custom Plan Builder**:
   - Company has an active subscription, but `OFFER_MANAGEMENT` was deselected during plan creation.
   - Dispatch of offer letter updates: Denied (`DENIED_FEATURE_NOT_ENTITLED`).
3. **Company Admin Silences Recruiter Alerts**:
   - Company policy override exists with `feature_key = CANDIDATE_RECRUITER_MESSAGING`, `policy_category = NOTIFICATION_ELIGIBILITY`, `enabled = false`.
   - Result: Permitted at Tier 2, but rejected at Tier 4 (`DENIED_COMPANY_OVERRIDE`).

