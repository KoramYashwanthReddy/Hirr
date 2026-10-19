# HirrApp Module 43: Audit Event Catalog & Lifecycle

## 1. Audit Event Contract

Every billing audit log entry adheres to a normalized enterprise contract persisted in `billing_audit_logs`:

| Field | Type | Description |
|---|---|---|
| `id` | BIGINT (PK) | Auto-incrementing primary key |
| `eventId` | VARCHAR(64) | Globally unique identifier (`SEC-AUD-{timestamp}-{uuid}`) |
| `action` | VARCHAR(100) | Business action performed (e.g., `SUBSCRIPTION_ACTIVATED`) |
| `eventCategory` | VARCHAR(50) | Event category: `SUBSCRIPTION`, `PAYMENT`, `REFUND`, `INVOICE`, `PLAN_PRICING`, `SECURITY`, `SYSTEM` |
| `actorType` | VARCHAR(50) | Actor type: `USER`, `COMPANY_ADMIN`, `SUPER_ADMIN`, `SYSTEM`, `SCHEDULED_JOB`, `WEBHOOK_PROCESSOR` |
| `actorId` | VARCHAR(100) | Authenticated user ID or system service identifier |
| `actorEmail` | VARCHAR(255) | Authenticated actor email or service name |
| `actorRole` | VARCHAR(100) | Effective role/authority context (e.g., `ROLE_SUPER_ADMIN`) |
| `billingAccountId` | BIGINT | Billing account identifier (indexed for tenant isolation) |
| `tenantId` | VARCHAR(100) | Organization or multi-tenant partition key |
| `targetEntity` | VARCHAR(100) | Affected entity type: `SUBSCRIPTION`, `PAYMENT_ORDER`, `REFUND`, `INVOICE`, `PLAN`, `CREDIT_LEDGER` |
| `targetEntityId` | VARCHAR(100) | ID of the affected resource |
| `outcome` | VARCHAR(50) | Action outcome: `SUCCESS`, `FAILURE`, `DENIED`, `REJECTED`, `PARTIAL_SUCCESS` |
| `severity` | VARCHAR(50) | Alert severity: `INFO`, `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `safeSummary` | VARCHAR(1000) | Human-readable sanitized summary of the event |
| `diffJson` | TEXT | Structured before-and-after change diff |
| `metadataJson` | TEXT | Operational metadata (sanitized of sensitive tokens) |
| `correlationId` | VARCHAR(100) | Distributed trace and request correlation ID |
| `idempotencyKey` | VARCHAR(100) | Request idempotency reference |
| `reason` | VARCHAR(500) | Justification provided for administrative changes |
| `partitionKey` | VARCHAR(100) | Tenant/global partition for cryptographic chaining |
| `chainSequence` | BIGINT | Monotonically increasing sequence number within partition |
| `previousHash` | VARCHAR(64) | SHA-256 hash of the immediate predecessor record in partition |
| `integrityHash` | VARCHAR(64) | Cryptographic SHA-256 hash over canonical event payload |
| `createdAt` | TIMESTAMP | Immutable creation timestamp |

---

## 2. Supported Financial & Administrative Workflows

### 2.1 Subscription Events (`SUBSCRIPTION`)
* `SUBSCRIPTION_CREATED`: Initiated checkout or direct creation.
* `SUBSCRIPTION_ACTIVATED`: Transitioned to active state upon successful payment.
* `SUBSCRIPTION_UPGRADED` / `SUBSCRIPTION_DOWNGRADED`: Plan changes with version tracking.
* `SUBSCRIPTION_CANCELLED` / `SUBSCRIPTION_RENEWED`: Lifecycle churn or automated continuation.
* `SUBSCRIPTION_OVERRIDE_APPLIED`: Administrative manual adjustment.

### 2.2 Payment Operations (`PAYMENT`)
* `PAYMENT_INITIATED`: Order created with gateway.
* `PAYMENT_VERIFIED`: Cryptographic signature verified and payment captured.
* `PAYMENT_FAILED` / `PAYMENT_DECLINED`: Provider failure or decline recorded.
* `PAYMENT_RECONCILED`: Discrepancy resolved via reconciliation engine.

### 2.3 Refund & Reversal Operations (`REFUND`)
* `REFUND_REQUESTED`: Initial eligibility evaluation.
* `REFUND_APPROVED` / `REFUND_REJECTED`: Decision recorded with reason and actor context.
* `REFUND_SUBMITTED` / `REFUND_CONFIRMED`: Gateway submission and confirmation.

### 2.4 Invoice & Financial Ledger (`INVOICE`)
* `INVOICE_FINALIZED`: Immutable financial snapshot established.
* `INVOICE_DOWNLOAD_AUTHORIZED`: Authorized billing member download.
* `CREDIT_LEDGER_ADJUSTMENT`: Financial credit balance adjustment with reason.

### 2.5 Plan & Pricing Governance (`PLAN_PRICING`)
* `PLAN_CREATED` / `PLAN_MODIFIED`: Catalog definition changes.
* `PRICE_CHANGED`: Monetary price changes tracked via `AuditDiffHelper`.
* `PLAN_PUBLISHED` / `PLAN_RETIRED`: Version lifecycle transitions.

### 2.6 Security & Administrative Accountability (`SECURITY`)
* `UNAUTHORIZED_ADMIN_ATTEMPT`: Unauthorized access attempt denied (severity `HIGH`).
* `CROSS_TENANT_ACCESS_DENIED`: BOLA/IDOR attempt blocked.
* `INTEGRITY_VERIFICATION_TRIGGERED`: Tamper verification sweep executed.
