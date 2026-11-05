# Email Provider Lifecycle, Diagnostics & Operations Runbook

## 1. Provider Lifecycle States

Email provider connectors in HirrApp transition across five defined operational lifecycle states managed by `EmailProviderRegistry`:

```
                 ┌───────────────┐
                 │  CONFIGURED   │
                 └───────┬───────┘
                         │
           ┌─────────────┴─────────────┐
           ▼                           ▼
    ┌──────────────┐            ┌──────────────┐
    │   ENABLED    │◄──────────►│   DISABLED   │
    └──────┬───────┘            └──────────────┘
           │
           ▼
    ┌──────────────┐
    │   DEGRADED   │
    └──────┬───────┘
           │
           ▼
    ┌──────────────┐
    │ UNAVAILABLE  │
    └──────────────┘
```

* `CONFIGURED`: Adapter bean is discovered and registered; credentials and endpoint syntax are verified.
* `ENABLED`: Provider is authorized to receive outbound email delivery requests.
* `DISABLED`: Provider is administratively suppressed or taken offline for maintenance.
* `DEGRADED`: Provider is exhibiting high failure rates, 429 throttling, or TLS handshake issues.
* `UNAVAILABLE`: Provider is unreachable or unconfigured.

---

## 2. Administrative Operations API

Privileged endpoints under `/api/admin/email-providers` are secured with `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.

### 2.1 Inspection
```bash
# List all registered providers and their capabilities
GET /api/admin/email-providers

# Inspect specific provider details, diagnostics, and recent audits
GET /api/admin/email-providers/SENDGRID
```

### 2.2 Dynamic Enablement / Disablement
```bash
# Disable SendGrid during incident response
POST /api/admin/email-providers/SENDGRID/disable
Content-Type: application/json

{
  "reason": "Incident INC-9481: SendGrid endpoint elevated 503 error rate"
}

# Re-enable SendGrid upon recovery
POST /api/admin/email-providers/SENDGRID/enable
Content-Type: application/json

{
  "reason": "Incident INC-9481 resolved by upstream status update"
}
```

### 2.3 Non-Sending Diagnostics
```bash
# Validate provider configuration and endpoint URI without dispatching real emails
POST /api/admin/email-providers/SENDGRID/diagnostics
```

Response:
```json
{
  "success": true,
  "diagnostics": {
    "providerId": "SENDGRID",
    "healthy": true,
    "status": "HEALTHY",
    "checkedAt": "2026-11-01T01:54:20Z",
    "details": {
      "configured": true,
      "keyMasked": "SG.***",
      "endpoint": "https://api.sendgrid.com/v3/mail/send",
      "validEndpointUri": true,
      "enabled": true
    }
  }
}
```

---

## 3. Audit Accountability

Every state transition produces an immutable record in `EmailProviderRegistry.getAuditHistory(providerId)` capturing:
* `providerId`: Target connector.
* `action`: `ENABLE` or `DISABLE`.
* `actor`: Identity of the administrator from Spring Security context.
* `reason`: Mandatory change justification.
* `previousState` & `newState`: State differencing.
* `timestamp`: ISO-8601 UTC timestamp.

