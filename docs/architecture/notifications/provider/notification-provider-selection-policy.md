# Email Provider Registry, Routing & Selection Policy

## 1. Architectural Principles

HirrApp separates provider selection from email dispatch logic. Application workflows never interact with specific provider adapters directly; all requests flow through `EmailProviderRouter`, which determines candidate eligibility based on configuration, capability matching, and operational health.

---

## 2. Selection & Routing Workflow

```
       Incoming Email Submission Command
                       │
                       ▼
    ┌──────────────────────────────────────┐
    │  EmailProviderRouter.resolveProviders│
    └──────────────────┬───────────────────┘
                       │
                       ▼
       ┌───────────────────────────────┐
       │ Primary Configured & Enabled? │───[No]──► Fallback to Secondary
       └───────────────┬───────────────┘
                       │ [Yes]
                       ▼
       ┌───────────────────────────────┐
       │ Module 43 Kill Switch Active? │───[Yes]─► Fallback to Secondary
       └───────────────┬───────────────┘
                       │ [No]
                       ▼
       ┌───────────────────────────────┐
       │ Capabilities Match Command?   │───[No]──► Ineligible
       └───────────────┬───────────────┘
                       │ [Yes]
                       ▼
           Primary Provider Selected
                       │
                       ▼
       ┌───────────────────────────────┐
       │ Failover Enabled in Config?   │
       └───────────────┬───────────────┘
                       │ [Yes]
                       ▼
         Secondary Provider Selected
```

---

## 3. Eligibility Verification Rules

A provider adapter is declared eligible if and only if:
1. **Registry Membership**: The provider ID exists in `EmailProviderRegistry`.
2. **Administrative Enablement**: `providerRegistry.isProviderEnabled(providerId) == true`.
3. **Module 43 Channel Gate**: `notification.channel.email.enabled` is NOT emergency-disabled.
4. **Module 43 Connector Gate**: `notification.email.provider.<id>.enabled` is NOT disabled.
5. **Capability Conformance**:
   - If `command.getHtmlBody()` is present, `capabilities.isHtmlSupported()` must be true.
   - If `command.getSafeHeaders()` is non-empty, `capabilities.isCustomHeadersSupported()` must be true.

---

## 4. Multi-Provider Failover Criteria

Failover from primary to secondary provider occurs **outside database transactions** only when all conditions are met:
1. `emailProperties.isFailoverEnabled() == true`.
2. Secondary provider adapter is genuinely registered and enabled.
3. Primary outcome is strictly `RETRYABLE_FAILURE`.
4. Primary error code is marked `safelyFailoverEligible` (e.g., `CONNECTION_TIMEOUT_BEFORE_SEND`, `TEMPORARY_PROVIDER_OUTAGE`, `PROVIDER_RATE_LIMITED`).

> [!CAUTION]
> Failover is **strictly forbidden** on `UNKNOWN_OUTCOME` (ambiguous socket read timeouts) or `PERMANENT_FAILURE` (credential errors, recipient syntax errors, domain rejections) to prevent duplicate delivery or cascading provider abuse.

