# Module 33: Notification Automation Security & Tenant Isolation

## 1. Security Architecture & Threat Model

The Notification Automation Engine operates as an autonomous decision engine triggered by inbound domain events and REST administrative calls. The security model addresses the following core threats:

| Threat Vector | Mitigation Strategy | Architectural Enforcement |
|---|---|---|
| **Arbitrary Code Execution (RCE)** | Complete rejection of dynamic script engines (SpEL, JS eval, Groovy, OGNL). | `AutomationConditionEvaluator` uses static declarative comparisons only. |
| **Denial of Service / Stack Overflow** | Recursive condition nesting and rule payload bloating. | `AutomationRuleValidator` strictly enforces $\text{depth} \le 5$ and $\text{conditions} \le 20$. |
| **SQL / Token Injection** | Malicious attribute keys in JSON payload or condition fields. | Field names strictly validated against regex `^[a-zA-Z0-9_.-]+$`. JPA parameterized queries used exclusively. |
| **Cross-Tenant Data Leakage** | Tenant A modifying or triggering automation actions for Tenant B. | Mandatory tenant isolation checks via `InternalTenantContext` on all repository queries. |
| **Privilege Escalation** | Company admins attempting to modify global platform automation rules. | Global rules require `ROLE_SUPER_ADMIN`; company rules require `ROLE_COMPANY_ADMIN`. |

---

## 2. Multi-Tenant Isolation Boundaries

All data access paths for automation rules and workflow executions enforce tenant scoping:

```sql
-- Safe Tenant Isolation Query in NotificationAutomationRuleRepository
SELECT r FROM NotificationAutomationRule r
WHERE r.status = 'ACTIVE'
  AND (r.tenantId = :tenantId OR r.tenantId IS NULL)
  AND r.triggerType = :triggerType
  AND (r.eventType = :eventType OR r.eventType IS NULL)
ORDER BY r.priority DESC
```

### Access Control Verification Matrix

```mermaid
flowchart TD
    REQ[Inbound REST Request] --> AUTH{JWT Validated?}
    AUTH -- No --> E401[401 Unauthorized]
    AUTH -- Yes --> RBAC{Has Role?}
    RBAC -- Neither --> E403[403 Forbidden]
    RBAC -- ROLE_SUPER_ADMIN --> PERMIT_GLOBAL[Access Granted (All Tenants)]
    RBAC -- ROLE_COMPANY_ADMIN --> T_CHECK{Matches Target Tenant ID?}
    T_CHECK -- No --> DENY[403 Forbidden - Tenant Access Denied]
    T_CHECK -- Yes --> EXEC[Execute Automation Operation]
```

- **Company Admin Access**: Can view, create, edit, activate, test, and cancel rules and executions belonging strictly to their authenticated `tenantId`.
- **Super Admin Access**: Can manage tenant-specific rules as well as platform-wide global rules (`tenantId IS NULL`).
- **Mismatched Tenant Access**: Attempting to query, update, or cancel another tenant's rule returns `AccessDeniedException` or `ResourceNotFoundException`.

---

## 3. Template Variable Sanitization

When notification actions construct messages using payload templates:
- Example: `"Interview with {candidateName} scheduled for {scheduledTime}"`
- The template interpolation engine extracts values strictly by key lookup in the event payload map.
- Placeholders that do not match keys in the payload are left harmlessly as raw text or sanitized defaults.
- No expression evaluation occurs inside template placeholders.

