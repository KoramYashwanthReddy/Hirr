# Notification Decision Reason Catalog

## 1. Executive Summary

This document establishes the canonical catalog of notification decision reason codes for the HirrApp Notification and Email Microservices architecture, updated for **Module 32**. Every code defines its evaluation stage, retryability, and visibility rules across recipients and administrators.

---

## 2. Reason Code Catalog & Governance Matrix

| Reason Code | Decision Stage | Terminal / Retryable | User-Visible Description | Internal Diagnostic Meaning |
| :--- | :--- | :--- | :--- | :--- |
| **`RELEVANT_OPERATIONAL`** | Relevance | Terminal Success | "Notification delivered based on operational event." | Event matched valid operational notification contract. |
| **`RELEVANT_SECURITY_MANDATORY`** | Relevance | Terminal Success | "Important account security notification." | Security-critical event granted mandatory override. |
| **`RELEVANT_TRANSACTIONAL`** | Relevance | Terminal Success | "Transactional business update." | Direct transactional notification (e.g. billing invoice). |
| **`IRRELEVANT_UNSUPPORTED_TYPE`** | Relevance | Terminal Failure | "Unsupported notification type." | Inbound event type is not supported by the system catalog. |
| **`IRRELEVANT_RECIPIENT_INACTIVE`** | Relevance | Terminal Failure | "Recipient account is inactive." | Recipient user account disabled, deleted, or suspended. |
| **`IRRELEVANT_STALE_EVENT`** | Relevance | Terminal Failure | "Notification expired before dispatch." | Event passed its configured `expiresAt` TTL threshold. |
| **`IRRELEVANT_ALREADY_DELIVERED`** | Relevance | Terminal Duplicate | "Notification already delivered." | Idempotency key already processed in current tenant context. |
| **`CROSS_TENANT_VIOLATION`** | Relevance / Security | Terminal Failure | "Access denied." | Caller tenant context does not match recipient/resource tenant. |
| **`MANDATORY_SECURITY_OVERRIDE`** | Relevance / Policy | Terminal Success | "Mandatory security communication." | User opt-outs bypassed for essential security channels. |
| **`UNAUTHENTICATED_CALLER`** | Security | Terminal Failure | "Authentication required." | Missing or invalid authentication token. |
| **`CHANNEL_SELECTED`** | Channel Selection | Terminal Success | "Channel qualified for delivery." | Channel passed all prerequisites, preferences, and entitlements. |
| **`PREFERENCE_CHANNEL_DISABLED`** | Channel Selection | Terminal Exclusion | "Disabled in user notification settings." | Recipient explicitly opted out of channel in preferences. |
| **`PREFERENCE_CATEGORY_DISABLED`** | Channel Selection | Terminal Exclusion | "Category disabled in settings." | Recipient explicitly opted out of this event category. |
| **`DEFERRED_QUIET_HOURS`** | Channel Selection | Retryable / Deferred | "Delayed during quiet hours." | Notification held or restricted to silent delivery during quiet hours. |
| **`DEFERRED_DIGEST`** | Channel Selection | Retryable / Deferred | "Batched into periodic digest." | Low-urgency notification batched for periodic delivery. |
| **`CHANNEL_NOT_OPERATIONAL`** | Channel Selection | Transient Failure | "Delivery service temporarily degraded." | Transport adapter reporting degraded or offline status. |
| **`CHANNEL_NOT_SUPPORTED_FOR_FEATURE`** | Channel Selection | Terminal Exclusion | "Channel not supported for feature." | Catalog does not permit this transport for the feature. |
| **`CHANNEL_MISSING_PREREQUISITE`** | Channel Selection | Terminal Exclusion | "Missing contact information." | Recipient lacks required endpoint (e.g. email, phone, push token). |
| **`SUBSCRIPTION_ENTITLEMENT_DENIED`** | Channel Selection | Terminal Exclusion | "Feature requires plan upgrade." | Tenant subscription tier lacks entitlement (e.g. webhooks). |
| **`RATE_LIMIT_EXCEEDED`** | Rate Limiting | Retryable / Throttled | "Rate limit exceeded. Try again later." | Tenant or user exceeded sliding window dispatch threshold. |
| **`RECIPIENT_SUPPRESSED`** | Suppression | Terminal Exclusion | "Recipient address suppressed." | Address present on bounce or complaint suppression list. |
| **`POLICY_SUPPRESSED`** | Policy Engine | Terminal Exclusion | "Suppressed by organization policy." | Company administrative policy rule suppressed notification. |
| **`FALLBACK_CHANNEL_ACTIVATED`** | Fallback | Terminal Success | "Delivered to in-app inbox." | Fallback channel engaged due to primary transport unavailability. |
| **`FALLBACK_PROHIBITED`** | Fallback | Terminal Exclusion | "Fallback prohibited." | Event policy explicitly prohibits secondary transport fallback. |
| **`DEPENDENCY_UNAVAILABLE_FAIL_CLOSED`**| Resilience | Retryable / Indeterminate | "Service dependency unavailable." | Upstream service failure forced fail-closed decision. |

---

## 3. Privacy & User-Facing Masking Rules

1. **Security Reasons**: Any decision resulting in `CROSS_TENANT_VIOLATION` or `UNAUTHENTICATED_CALLER` returns generic `Access Denied` without leaking internal tenant IDs or entity presence.
2. **Subscription Denials**: Ordinary recipients are not shown commercial plan details; only company administrators receive `SUBSCRIPTION_ENTITLEMENT_DENIED` explanations.
3. **Suppression Details**: Ordinary users receive clean messages (e.g. "Delivered to in-app inbox"), while operators see specific bounce classifications (e.g. `HARD_BOUNCE`, `COMPLAINT`).

