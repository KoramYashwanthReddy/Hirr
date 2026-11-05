# Module 23 — User Notification Preferences and Policy Evaluation

## 1. Multi-Channel Preferences Model

HirrApp supports granular user control over communication channels while enforcing regulatory and security guarantees:

- **Channels Supported**:
  - `inAppEnabled`: In-app notification bell and inbox stream.
  - `emailEnabled`: Outbound transactional and informative emails.
  - `smsEnabled`: High-urgency SMS alerts (where provisioned).
  - `pushEnabled`: Web push and mobile notification alerts.

---

## 2. Policy-Based Exemption Hierarchy

In accordance with Module 17 policy rules and regulatory compliance (GDPR, CAN-SPAM):

```mermaid
flowchart TD
    Event["Inbound Notification Event"] --> CheckCategory{"Check Category / Purpose"}
    
    CheckCategory -- "ESSENTIAL_SECURITY_AND_COMPLIANCE" --> BypassAll["BYPASS PREFERENCES & QUIET HOURS\nImmediate Delivery (Cannot Opt Out)"]
    CheckCategory -- "TRANSACTIONAL_OPERATIONAL" --> CheckChannel{"Check Specific Channel Opt-Out"}
    CheckCategory -- "MARKETING_ENGAGEMENT / PROMOTIONAL" --> CheckConsent{"Check Explicit User Consent"}

    CheckChannel -- "Channel Enabled" --> EvaluateQuietHours{"Evaluate Quiet Hours"}
    CheckChannel -- "Channel Disabled by User" --> SuppressChannel["Channel Suppressed (Audit Logged)"]

    CheckConsent -- "No Consent or Suppressed" --> Discard["DROPPED / SUPPRESSED"]
    CheckConsent -- "Consented" --> CheckDigest{"User Configured for Digest?"}

    CheckDigest -- Yes --> QueueDigest["Defer to Digest Batch"]
    CheckDigest -- No --> EvaluateQuietHours

    EvaluateQuietHours -- In Quiet Window --> DeferQuiet["Defer Delivery until Window End"]
    EvaluateQuietHours -- Outside Window --> ImmediateSend["Deliver Immediately"]
```

### Essential Categories That Cannot Be Disabled:
1. `ACCOUNT_RECOVERY` (Password reset, MFA verification).
2. `SECURITY_ALERT` (New device login, suspicious session termination).
3. `COMPLIANCE_DIGEST` / `SYSTEM_ALERT` (Mandatory policy updates, terms changes).

Even if a user sets `emailEnabled = false`, essential security events continue to be delivered via email to prevent account lockouts and security breaches.

