# Notification Entitlement Decision Contract

## 1. Overview & Integration with Module 27

The **Notification Entitlement Decision Contract** specifies the formal schema and behavior for pre-flight and in-line entitlement checks. It maps the canonical features defined in Module 27 to authoritative subscription entitlements from the Billing Service and metered usage quotas.

---

## 2. Decision Contract Schema

### 2.1 Request Schema (`EvaluateEntitlementRequest`)
```json
{
  "featureId": "ENTERPRISE_WEBHOOK",
  "tenantId": 100,
  "userId": 200,
  "idempotencyKey": "idemp-req-8483"
}
```

### 2.2 Response Schema (`EntitlementDecisionResponseDto`)
```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Entitlement evaluation completed",
  "data": {
    "allowed": true,
    "featureId": "ENTERPRISE_WEBHOOK",
    "featureKey": "ENTERPRISE_WEBHOOK",
    "companyId": 100,
    "userId": 200,
    "reasonCode": "ALLOWED",
    "message": "Notification operation is authorized and entitled",
    "activePlan": "ENTERPRISE",
    "reservationId": "res-94b281f6-b183-4e8c-859a-6c189b38f8b1",
    "cached": false,
    "degraded": false
  },
  "timestamp": "2026-10-31T22:20:53.042"
}
```

---

## 3. Machine-Readable Denial Reason Taxonomy

| Reason Code | HTTP Status | Description | User Facing Action |
|---|---|---|---|
| `ALLOWED` | `200 OK` | Operation authorized and quota reserved | Proceed with dispatch |
| `MANDATORY_SECURITY_BYPASS` | `200 OK` | System security notice overriding checks | Deliver immediately |
| `FEATURE_NOT_ENTITLED` | `403 Forbidden` | Feature not included in active plan tier | Prompt user to upgrade subscription |
| `SUBSCRIPTION_INACTIVE` | `403 Forbidden` | Subscription is expired, canceled, or unpaid | Prompt user to renew payment method |
| `USAGE_LIMIT_REACHED` | `403 Forbidden` | Current period usage quota fully consumed | Prompt user to purchase quota add-on |
| `RATE_LIMIT_EXCEEDED` | `429 Too Many Requests` | Request velocity exceeds tier burst threshold | Back off and retry after `Retry-After` |
| `TENANT_CONTEXT_INVALID` | `403 Forbidden` | Request tenant does not match security token | Reject cross-tenant attempt |
| `ENTITLEMENT_STATE_UNAVAILABLE`| `503 Service Unavailable`| Billing domain unreachable; failed closed | Retry request after delay |
| `ENFORCEMENT_DEPENDENCY_UNAVAILABLE` | `503 Service Unavailable`| Database/Redis dependency failure | Alert operations team |

---

## 4. Upstream & Downstream Integration Contracts

- **Module 27 Integration:** Consumes `NotificationFeatureDefinition.getRequiredEntitlementId()` and `getRateLimitPolicyKey()`.
- **Module 29 Preparation:** Defines the subscription cache invalidation hook `SubscriptionEntitlementClient.invalidateCache(companyId)` triggered when `subscription.plan-changed` or `subscription.cancelled` events arrive.
- **Module 30 Preparation:** Exposes quota status via `NotificationUsageAccountingService.getUsageStatus(...)` for policy overrides and tenant-specific delivery routing.

