# Module 28 — Integration Versioning & Change Management

## 1. Overview & Architecture

Module 28 extends HirrApp's Enterprise Integration Platform with enterprise-grade integration versioning, visual diffing, deterministic change classification, automated risk assessment, formal approval controls with separation of duties, real dependency impact analysis, and controlled activation and rollback.

Rather than introducing an isolated or competing versioning engine, Module 28 directly builds upon the foundations laid by Module 27 (`IntegrationEnvironmentConfig`, `IntegrationEnvironmentConfigAudit`, and `EnvironmentLifecycleStatus`), establishing an immutable configuration lineage with cryptographically verified checksums and strict gating controls.

```
+----------------------------------------------------------------------------------------------------+
|                                    Integration Configuration Lineage                               |
|                                                                                                    |
|  [ Revision 1: DRAFT ]                                                                             |
|        │                                                                                           |
|        ▼                                                                                           |
|  [ Revision 2: PENDING_REVIEW ] ──► [ Change Approval Workflow ] ──► [ ACTIVATED (v2 Active) ]    |
|        │                               (Separation of Duties)                     │                |
|        ▼                                                                          ▼                |
|  [ Revision 3: BREAKING / CRITICAL ] ──► [ Real Dependency Impact Analysis ]      │                |
|        │                                    - Workflows (AutomationRule)          │                |
|        ▼                                    - Webhooks (WebhookConfig)            │                |
|  [ Revision 4: Safe Rollback to v2 ] ◄────────────────────────────────────────────┘                |
|    (Creates new immutable revision citing source v2)                                               |
+----------------------------------------------------------------------------------------------------+
```

---

## 2. Immutability & Version Lineage Model

### 2.1 Configuration Lineage Tracking
Each revision of `IntegrationEnvironmentConfig` tracks:
- `parentConfigId`: Direct pointer to the previous revision in the lineage.
- `versionSequence`: Monotonically increasing revision number per integration configuration.
- `configChecksum`: Canonical SHA-256 hash computed over sanitized, alphabetically sorted key-value configuration pairs.
- `changeSummary`: Human-readable description of rationale.
- `changeClassification`: Deterministic classification (`DOCUMENTATION_ONLY`, `NON_BREAKING`, `CONFIGURATION_CHANGE`, `SECURITY_SENSITIVE`, `POTENTIALLY_BREAKING`, `BREAKING`).
- `riskLevel`: Evaluated risk rating (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`).
- `approvalStatus`: State in the change control cycle (`DRAFT`, `PENDING_REVIEW`, `APPROVED`, `REJECTED`, `CHANGES_REQUESTED`, `ACTIVATED`, `CANCELLED`).
- `compatibilityStatus`: Schema and adapter validation assessment (`VALIDATED`, `INVALID`, `WARNING`, `UNKNOWN`, `BLOCKED`).

### 2.2 Immutability Guarantees
- Revisions in `PENDING_REVIEW`, `APPROVED`, or `ACTIVATED` states cannot be mutated. Any subsequent edit generates a new draft revision citing the predecessor.
- If a configuration's underlying properties are modified after approval submission, the SHA-256 checksum mismatch automatically flags the approval as stale and prevents unauthorized activation.
- Safe rollback never erases historical revisions; instead, it synthesizes a new immutable revision cloning the target snapshot's properties while attributing the origin in the audit log.

---

## 3. Comparison Engine & Secret Redaction

The `IntegrationVersionComparisonService` delivers structured, field-level difference comparisons between two authorized revisions:

1. **Deterministic Normalization**: Configuration JSON and properties maps are flattened and evaluated symmetrically (detecting `ADDED`, `REMOVED`, `MODIFIED`, and `UNCHANGED` keys).
2. **Secret Redaction**:
   - Reuses `IntegrationLogSanitizer` patterns.
   - Keys matching sensitive heuristics (e.g., `*secret*`, `*token*`, `*password*`, `*key*`, `*credential*`, `*auth*`) have their previous and proposed values redacted with `[REDACTED]`.
   - Structural differences in secret fields are detected (e.g., "secret updated") without leaking plain-text values into logs, diff payloads, or UI views.
3. **Tenant & Authorization Isolation**: Both source and target configurations are verified against tenant and company boundaries before running comparisons, preventing cross-tenant IDOR leakage.

---

## 4. Change Classification & Risk Assessment

Evaluated deterministically by `IntegrationRiskAssessmentService`:

| Classification | Trigger Conditions | Default Risk Level | Approval Required |
| :--- | :--- | :--- | :--- |
| `DOCUMENTATION_ONLY` | Only descriptions, labels, or documentation fields changed | `LOW` | Optional |
| `NON_BREAKING` | Additions of non-critical fields in non-production environments | `LOW` | Optional |
| `CONFIGURATION_CHANGE` | Timeouts, retry counts, batch sizes, non-security toggles | `MEDIUM` | Policy-based |
| `SECURITY_SENSITIVE` | Authentication type, OAuth scopes, tokens, client credentials | `HIGH` | Required |
| `POTENTIALLY_BREAKING` | Endpoint URLs, API versions, deprecated property updates | `HIGH` | Required |
| `BREAKING` | Removal of required properties, protocol or format changes | `CRITICAL` | Required |

In `PRODUCTION` environments, any changes classified higher than `DOCUMENTATION_ONLY` or `NON_BREAKING` automatically escalate to `HIGH` or `CRITICAL` risk and strictly mandate approval.

---

## 5. Change Approval Workflow & Separation of Duties

Managed by `IntegrationChangeApprovalService` and stored in `integration_config_approvals`:

1. **Submission**:
   - The initiating author submits a draft or modified revision for formal review with a proposed change summary and schedule window.
   - The revision transitions to `PENDING_REVIEW` with its content checksum locked.
2. **Separation of Duties (Four-Eyes Principle)**:
   - For `PRODUCTION` environments or changes rated `HIGH` or `CRITICAL`, self-approval is forbidden (`authorUserId != approverUserId`).
   - Non-production or low-risk changes may permit self-approval only if explicitly configured in environment policies.
3. **Approval Lifecycle**:
   - Authorized reviewers can `APPROVE`, `REJECT`, or mark `CHANGES_REQUESTED` with audit feedback.
   - Approval records are bound to the immutable revision ID and its exact checksum.
   - If the configuration is tampered with or modified post-approval, checksum verification rejects activation.

---

## 6. Persisted Dependency Impact Analysis

Rather than fabricating hypothetical dependencies, `IntegrationChangeImpactAnalysisService` inspects actual persisted domain relationships:

1. **Automated Workflows (`AutomationRuleRepository`)**:
   - Scans active automation rules whose action types or trigger configurations reference the integration identifier.
   - Flags breaking payload changes as `HIGH_RISK` impact on automated business operations.
2. **Outbound Webhooks (`WebhookConfigRepository`)**:
   - Queries configured webhooks subscribed to integration-level events.
   - Identifies event dispatch risks and serialization changes.
3. **Operational Alert Monitors (`IntegrationAlertRuleRepository`)**:
   - Identifies active threshold rules monitoring error rates, latency spikes, or downtime for the integration.
   - Flags changes affecting monitoring health telemetry.
4. **Environment Tiers & Promotion Pipelines**:
   - Identifies downstream environments (e.g., Staging ➔ Production) that consume the configuration tier.
   - Provides actionable mitigation recommendations before promotion.

---

## 7. Controlled Activation & Safe Rollback

Managed by `IntegrationVersionManagementService`:

- **Activation Gating**:
  - Requires valid schema and adapter validation status (`VALIDATED`).
  - Requires approved review status (`APPROVED`) if the change classification is security-sensitive, potentially breaking, or targeting Production.
  - Re-verifies content checksum integrity at point-of-activation.
  - Deactivates previous active revisions atomically within a single transactional boundary (`@Transactional`).
- **Controlled Rollback**:
  - Validates that the target historical version belongs to the same environment, tenant, and integration.
  - Synthesizes a new revision copying the target's sanitized configuration properties, referencing the rollback source revision, and incrementing the version sequence.
  - Emits full audit events to `IntegrationEnvironmentConfigAuditRepository` with actor identity and timestamp.

---

## 8. REST API Reference

All endpoints are secured with Spring Security (`@PreAuthorize("hasRole('ADMIN')")`), tenant verification, and parameterized path validations.

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/integrations/environments/{envId}/versions` | List all historical revisions with metadata and checksums |
| `POST` | `/api/v1/integrations/environments/{envId}/versions` | Create a new configuration revision |
| `GET` | `/api/v1/integrations/environments/{envId}/versions/{configId}` | Retrieve detailed version specification |
| `GET` | `/api/v1/integrations/environments/{envId}/versions/compare?sourceId={id}&targetId={id}` | Compare two versions with sanitized field differences |
| `GET` | `/api/v1/integrations/environments/{envId}/versions/{configId}/impact-analysis` | Perform real dependency impact analysis |
| `POST` | `/api/v1/integrations/environments/{envId}/versions/{configId}/activate` | Controlled activation with approval and checksum gating |
| `POST` | `/api/v1/integrations/environments/{envId}/versions/{configId}/rollback` | Safe rollback to a previous valid revision |
| `POST` | `/api/v1/integrations/environments/{envId}/changes/submit` | Submit configuration revision for change approval review |
| `GET` | `/api/v1/integrations/environments/{envId}/changes/pending` | List pending change approval requests |
| `POST` | `/api/v1/integrations/environments/{envId}/changes/{approvalId}/decision` | Record approval decision (APPROVE, REJECT, CHANGES_REQUESTED) |
| `POST` | `/api/v1/integrations/environments/{envId}/changes/{approvalId}/cancel` | Cancel an outstanding change approval request |

---

## 9. Frontend Integration

Integrated seamlessly into HirrApp's Environment Management dashboard at `/app/integrations/environments/`:
- **Version History & Diff Tab**: Real-time table displaying sequence numbers, checksums, classification badges, risk pills, and direct actions (`Compare`, `Impact Analysis`, `Submit Review`, `Activate`, `Rollback`).
- **Visual Diff Modal**: Side-by-side or field-level comparison inspector showing added, modified, and removed properties with automatic secret masking.
- **Dependency Impact Modal**: Breakdown of affected workflows, webhooks, alert rules, and downstream environments with risk ratings and mitigation advice.
- **Change Approval Modal**: Submit reviews and execute review decisions with separation of duties enforcement.
