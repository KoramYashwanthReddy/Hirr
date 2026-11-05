# Channel Eligibility Evaluator Architecture

## 1. Overview & Problem Statement

Prior to Module 27, notification channel selection was handled directly by delivery dispatchers, risking delivery of notifications to unverified endpoints, violating recipient quiet hours, or inappropriately respecting user opt-outs during critical account security emergencies.

The **Channel Eligibility Evaluator** (`ChannelEligibilityEvaluator`) is a deterministic decision engine that evaluates whether a given notification feature is eligible for dispatch over a target delivery channel for a specific recipient context.

```
       +-------------------------------------------------------+
       |        Channel Eligibility Evaluation Pipeline        |
       +-------------------------------------------------------+
                                  |
                                  v
                    +---------------------------+
                    | 1. Feature Catalog Check  | -> Unknown -> Ineligible
                    +---------------------------+
                                  |
                                  v
                    +---------------------------+
                    | 2. Channel Support Check  | -> Unsupported -> Ineligible
                    +---------------------------+
                                  |
                                  v
                    +---------------------------+
                    | 3. Transport Avail Check  | -> Not Operational -> Ineligible
                    +---------------------------+
                                  |
                                  v
                    +---------------------------+
                    | 4. Technical Prerequisites| -> Missing Endpoint -> Ineligible
                    +---------------------------+
                                  |
                                  v
                    +---------------------------+
                    | 5. Tenant Isolation Check | -> Cross-Tenant -> Ineligible
                    +---------------------------+
                                  |
                                  v
                    +---------------------------+
                    | 6. Mandatory Security?    | -- Yes --> Eligible (Bypass)
                    +---------------------------+
                                  | No
                                  v
                    +---------------------------+
                    | 7. User Preference Consent| -> Opted Out -> Ineligible
                    +---------------------------+
                                  | Permitted
                                  v
                    +---------------------------+
                    | 8. Quiet Hours Window?    | -- In Window --> Deferred
                    +---------------------------+
                                  | Not in Window
                                  v
                      [ ELIGIBLE FOR DISPATCH ]
```

---

## 2. Evaluation Step Matrix

| Step | Check | Success Condition | Failure Outcome | Reason Code |
|---|---|---|---|---|
| **1. Feature Lookup** | Validates `featureId` against `NotificationFeatureCatalog` | Registered in catalog | Ineligible | `UNKNOWN_FEATURE` |
| **2. Channel Support** | Validates channel is in `feature.getSupportedChannels()` | Supported | Ineligible | `CHANNEL_NOT_SUPPORTED_FOR_FEATURE` |
| **3. Operational Transport** | Validates `channel.isOperational()` | Operational transport available | Ineligible | `CHANNEL_NOT_OPERATIONAL` |
| **4. Technical Prerequisites** | Checks RFC-5322 email for EMAIL, valid URL for WEBHOOK, valid userId for IN_APP/WEBSOCKET | All endpoint constraints met | Ineligible | `MISSING_EMAIL_ADDRESS`, `MISSING_WEBHOOK_URL`, `MISSING_USER_ID` |
| **5. Tenant Isolation** | Matches `companyId` against `InternalTenantContext.getCompanyId()` | Context matches or neutral | Ineligible | `TENANT_CONTEXT_MISMATCH` |
| **6. Mandatory Security Bypass** | Evaluates `feature.isMandatorySecurity()` | If true, overrides opt-outs on essential channels | Bypasses opt-outs | `MANDATORY_SECURITY_BYPASS` |
| **7. Preference Consent** | Evaluates user global, channel, and category preferences | Channels & categories enabled | Ineligible | `NOTIFICATIONS_DISABLED_BY_USER`, `USER_OPTED_OUT_OF_EMAIL`, `USER_OPTED_OUT_OF_IN_APP` |
| **8. Quiet Hours** | Evaluates `quietHoursEvaluationService.isInQuietHours()` | Instant outside quiet hours | Deferred | `DEFERRED_QUIET_HOURS` |
| **9. Final Determination** | All checks satisfied | Eligible for immediate queueing | Eligible | `ELIGIBLE` |

---

## 3. Mandatory Security Bypass Policy

Under GDPR, CCPA, and enterprise security compliance, users cannot opt out of critical security notices such as:
- Credential changes (`AUTH_SECURITY_ACCOUNT_CHANGED`)
- Account suspensions (`ADMIN_ACCOUNT_SUSPENDED`, `COMPANY_SUSPENDED`)
- Password reset challenges (`AUTH_PASSWORD_RESET_REQUESTED`)

When `feature.isMandatorySecurity() == true`:
1. User email opt-out (`emailNotificationsEnabled = false`) is ignored.
2. User in-app opt-out (`inAppNotificationsEnabled = false`) is ignored.
3. Quiet hours deferral is never applied (`quietHoursApplicable = false`).
4. Result explicitly flags `bypassApplied = true` and `reasonCode = "MANDATORY_SECURITY_BYPASS"` for audit compliance.

---

## 4. REST Eligibility Evaluation Endpoint

The evaluator is accessible to internal services and frontend pre-flight checks:

**Request:**
```http
POST /api/v1/notification-catalog/evaluate-eligibility
Content-Type: application/json

{
  "featureId": "AUTH_PASSWORD_RESET",
  "channel": "EMAIL",
  "userId": 200,
  "recipientEmail": "user@example.com"
}
```

**Response:**
```json
{
  "success": true,
  "message": "Channel eligibility evaluated successfully",
  "data": {
    "eligible": true,
    "deferred": false,
    "bypassApplied": true,
    "channel": "EMAIL",
    "featureId": "AUTH_PASSWORD_RESET",
    "reasonCode": "MANDATORY_SECURITY_BYPASS",
    "message": "Mandatory security notification overrides user preference opt-outs",
    "requiredEntitlementId": null,
    "evaluatedAt": "2026-10-31T22:08:30.097Z"
  }
}
```

