# Notification Subscription Consistency & Tenant Isolation Policy

## 1. Architectural Consistency Model

The HirrApp notification domain operates under an **Eventual Consistency with Authoritative Reconciliation** model.

| Dimension | Policy Specification |
| :--- | :--- |
| **Data Authority** | The **Billing Microservice** is the sole authoritative system of record for company subscriptions, billing schedules, and plan contracts. |
| **Notification Projection** | The notification service maintains a read-optimized, bounded projection (`notification_subscription_projections`) solely for low-latency entitlement checks. |
| **Write Isolation** | The notification service **never** writes to billing database tables or mutates billing invoices. |
| **Reconciliation Priority** | Authoritative billing state supersedes local projection state **unless** the local projection possesses a higher aggregate version ($v_{\text{local}} > v_{\text{billing}}$). |
| **Failure Semantics** | In the event of a billing service partition or network failure, the notification service **fails closed** for unknown features while preserving cached local allowances for existing active tenants. |

---

## 2. Distributed Tenant Isolation Policy

All notification subscription operations enforce strict tenant boundary fences to prevent multi-tenant data leakage or unauthorized cross-tenant quota manipulation:

```mermaid
graph TD
    Request[Incoming API Request] --> CheckHeader{InternalTenantContext Bound?}
    CheckHeader -->|No Context (Admin/Internal)| AllowAdmin[Verify Role: ADMIN / SUPER_ADMIN / INTERNAL_SERVICE]
    CheckHeader -->|Context Bound: companyId = X| CompareTenant{Target companyId == X?}
    
    CompareTenant -->|Equal| Execute[Execute Projection Query or Reconciliation]
    CompareTenant -->|Mismatch: Target != X| Deny[403 FORBIDDEN: Tenant Isolation Violation]
    
    AllowAdmin --> Execute
```

### 2.1 Enforcement Rules

1. **Context Verification**: Every request dispatched through the API Gateway carries `X-Tenant-ID` which is bound to `InternalTenantContext`.
2. **Tenant Scoping in Controller**:
   ```java
   Long activeTenant = InternalTenantContext.getCompanyId();
   if (activeTenant != null && !activeTenant.equals(companyId)) {
       log.warn("Access denied: Tenant {} attempted to access projection for company {}", activeTenant, companyId);
       return ResponseEntity.status(HttpStatus.FORBIDDEN)
               .body(ApiResponse.error("Access denied: Tenant isolation violation", "FORBIDDEN"));
   }
   ```
3. **Privileged Operations**: Batch sweep operations (`/api/v1/subscription-projections/reconcile-stale`) are strictly restricted to service-to-service calls or superadmin users; requests bearing tenant context are rejected with 403 Forbidden.

---

## 3. SLA & Drift Detection

- **Target Sync Latency**: Event-driven projection synchronization target SLA is $\le 250\text{ ms}$ from broker publication.
- **Maximum Acceptable Drift Window**: Bounded reconciliation sweeps ensure any lost event or dropped packet is corrected within 24 hours.
- **Observability**: Any projection marked `BILLING_UNREACHABLE` or `SKIPPED_LOCAL_NEWER` emits warning-level metrics to Prometheus/Grafana alerts for operations inspection.

