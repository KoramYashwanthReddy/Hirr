# Module 17: Policy Domain Model, Precedence & Conflict Resolution

## 1. Policy Domain Model
- **Master Entity**: [`NotificationPolicy`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationPolicy.java) (`notification_policies` table)
- **Immutable Version Snapshot Entity**: [`NotificationPolicyVersion`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationPolicyVersion.java) (`notification_policy_versions` table)
- **Priority Model**: [`NotificationPriority`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationPriority.java) (`LOW(1)`, `NORMAL(2)`, `HIGH(3)`, `CRITICAL(4)`)

## 2. Policy Scopes & Specificity Hierarchy
Policies are evaluated across four typed scopes defined in [`PolicyScopeType`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/PolicyScopeType.java):

| Tier | Scope Type | Specificity Rank | Matching Criteria |
| :--- | :--- | :--- | :--- |
| **1 (Highest)** | `TENANT_SCOPED` | `400` | Matches `tenantId` AND optional `targetNotificationType` / `targetPurpose` |
| **2** | `NOTIFICATION_TYPE` | `300` | Global rule matching exact `targetNotificationType` |
| **3** | `COMMUNICATION_PURPOSE` | `200` | Global rule matching `CommunicationPurpose` |
| **4 (Lowest)** | `GLOBAL_DEFAULT` | `100` | Platform-wide fallback (`GLOBAL_DEFAULT_POLICY`) |

## 3. Deterministic Precedence & Conflict Resolution Algorithm
When multiple `ACTIVE` policies match the evaluation context within their `[effectiveFrom, effectiveUntil]` window:
1. **Specificity Rank**: Higher `PolicyScopeType.specificityRank` always wins (`TENANT_SCOPED` > `NOTIFICATION_TYPE` > `COMMUNICATION_PURPOSE` > `GLOBAL_DEFAULT`).
2. **Explicit Precedence**: Within the same `PolicyScopeType`, higher numeric `precedence` (`1..1000`) wins.
3. **Equal-Precedence Conflict Resolution**: If two or more active policies tie on both `PolicyScopeType` and `precedence`:
   - The engine resolves the conflict deterministically using **most-restrictive outcome first** (`SUPPRESS (3)` > `DEFER (2)` > `ALLOW (1)`).
   - Permitted channels are narrowed to the **intersection** of the tied policies' allowed channels.
   - Lexical `policyKey` ordering (`A-Z`) provides the final deterministic tie-breaker.
   - `PolicyReasonCode.POLICY_CONFLICT_RESOLVED_RESTRICTIVE` is appended to the decision's `reasonCodes`.

## 4. Decision Outcomes & Reason Codes
### Decision Outcomes ([`PolicyDecisionOutcome`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/PolicyDecisionOutcome.java))
- `ALLOW`: Notification proceeds to persistence and permitted channel dispatch.
- `DEFER`: Notification is persisted in `NotificationLifecycleStatus.PENDING` without immediate outbound dispatch.
- `SUPPRESS`: Notification is intentionally suppressed by policy or user preference; no delivery occurs.
- `REJECT`: Notification is rejected due to security, tenant isolation, recipient ineligibility, unsupported channel/version, or fail-closed policy store outage.

### Stable Reason Codes ([`PolicyReasonCode`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/PolicyReasonCode.java))
| Reason Code | Meaning | Final / Informational | Proceed? | Retryable? |
| :--- | :--- | :--- | :--- | :--- |
| `POLICY_MATCHED` | An active versioned policy matched the context | Informational | Depends on outcome | N/A |
| `DEFAULT_POLICY_APPLIED` | Built-in default policy used when no custom policy matched | Informational | Yes | N/A |
| `EXPLICIT_POLICY_SUPPRESSION` | Matched active policy configured with `SUPPRESS` | Final | No | No |
| `EXPLICIT_POLICY_DEFER` | Matched active policy configured with `DEFER` | Final (`PENDING`) | Deferred | Yes |
| `RECIPIENT_NOT_ELIGIBLE` | Recipient role/category is ineligible for the notification workflow | Final (`REJECT`) | No | No |
| `RECIPIENT_ACCOUNT_RESTRICTED` | Recipient account is inactive/suspended/deleted | Final (`REJECT`) | No | No |
| `CROSS_TENANT_VIOLATION` | Caller tenant does not match target notification tenant | Final (`REJECT`) | No | No |
| `CONSENT_NOT_GRANTED` | Consent store unavailable (fail-closed) | Final (`SUPPRESS`) | No | Yes |
| `PREFERENCE_DISABLED` | Recipient opted out via `NotificationPreference` | Final (`SUPPRESS`) | No | No |
| `MANDATORY_SECURITY_BYPASS_GUARD` | Prevented suppression of `ESSENTIAL_SECURITY_AND_COMPLIANCE` | Informational | Yes (`ALLOW`) | N/A |
| `CHANNEL_RESTRICTED_BY_POLICY` | One or more channels excluded by policy allowlist | Informational | Yes (remaining) | N/A |
| `CHANNEL_NOT_ALLOWED` | Zero channels remain after policy + consent intersection | Final (`SUPPRESS`) | No | No |
| `UNSUPPORTED_CHANNEL_REJECTED` | Requested channel (`SMS`/`PUSH`) is not operational | Final / Info | Only if valid remain | No |
| `PRIORITY_ASSIGNED` | Priority assigned by policy or purpose default | Informational | Yes | N/A |
| `PRIORITY_CLAMPED_BY_POLICY` | Requested priority clamped to policy `[minPriority, maxPriority]` | Informational | Yes | N/A |
| `POLICY_CONFLICT_RESOLVED_RESTRICTIVE` | Equal-precedence conflict resolved via most-restrictive rule | Informational | Depends on outcome | N/A |
| `POLICY_INVALID` | Missing userId/type or unsupported event version | Final (`REJECT`) | No | No |
| `POLICY_EVALUATION_UNAVAILABLE` | Policy DB outage; fail-closed for non-essential notifications | Final (`REJECT`) | No | Yes |

