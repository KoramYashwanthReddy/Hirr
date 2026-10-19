# HirrApp Module 43: Billing Audit Trail & Administrative Accountability Engine Architecture

## 1. Executive Summary

The **Billing Audit Trail & Administrative Accountability Engine** provides a centralized, reliable, searchable, and tamper-evident audit system recording critical billing lifecycle events and administrative changes across subscriptions, payments, refunds, invoices, credit ledger, pricing, quotas, and security boundaries.

### Critical Architectural Principles
> **Audit records must accurately and irrevocably reflect the business operations they describe.**
> * **Append-Only Immutability**: Historical audit events cannot be modified or deleted via application APIs or standard JPA operations. Lifecycle callbacks reject mutating operations.
> * **Cryptographic Tamper-Evidence**: Per-tenant partition SHA-256 hash chaining ensures that modified, reordered, or deleted records are deterministically detected.
> * **Trusted Identity Attribution**: Actor attribution is derived authoritatively from `SecurityContextHolder` or verified internal worker contexts—never accepted blindly from untrusted request bodies.
> * **Zero Secret Exposure**: Automatic centralized redaction sanitizes tokens, passwords, API keys, CVVs, and card numbers across summaries, diffs, reasons, and metadata before persistence.
> * **Transactional Consistency**: Authoritative financial transitions and required audit records commit atomically; outbox events reliably broadcast committed changes downstream.

---

## 2. Core Architectural Components

```mermaid
graph TD
    Client([User / Admin / Webhook / Worker]) -->|HTTP / Service Call| ServiceLayer[Billing Domain Services]
    ServiceLayer -->|Transaction Boundary| DB[(PostgreSQL)]
    ServiceLayer -->|Record Audit Event| AuditService[BillingAuditTrailService]
    AuditService -->|Mask Secrets| Redactor[Centralized Regex Redactor]
    AuditService -->|Compute Field Diffs| DiffHelper[AuditDiffHelper]
    AuditService -->|Append-Only Hash Link| IntegrityEngine[AuditIntegrityService]
    IntegrityEngine -->|Fetch Previous Hash| AuditRepo[(billing_audit_logs)]
    IntegrityEngine -->|Compute SHA-256| Hasher[SHA-256 Canonical Serializer]
    AuditService -->|Publish Committed Event| Outbox[ReliableOutboxEventPublisher]
    Outbox -->|Transactional Outbox| OutboxTable[(outbox_events)]
    SuperAdmin([Super Admin Console]) -->|Search / Verify / Export| AdminController[SuperAdminBillingAuditController]
    Customer([Tenant Admin]) -->|View Scoped Account History| CustomerController[BillingAccountController]
```

1. **BillingAuditTrailService & Impl**: Centralized service orchestrating event creation, security context actor resolution, tenant ownership determination, sensitive field redaction, and reliable outbox publishing.
2. **AuditIntegrityService & Impl**: Cryptographic integrity engine maintaining sequential SHA-256 hash chains partitioned by tenant/scope. Executes verification sweeps across time ranges, individual records, and partition sequences to detect payload alterations or chain disruptions.
3. **AuditDiffHelper**: Utility computing structured before-and-after change diffs with allowlisted fields and automatic secret masking, avoiding JPA entity leaks.
4. **BillingAuditLogEntity & Repository**: JPA entity configured with `@PreUpdate` and `@PreRemove` barriers to prevent mutations. Leverages compound indexes for query efficiency.
5. **SuperAdminBillingAuditController**: Administrative REST API providing dashboard telemetry, filtered audit search, resource history timelines, tamper verification execution, verification run lookups, and formula-injection-safe CSV exports.
6. **BillingAccountController**: Tenant-scoped customer API enforcing strict IDOR defense and ownership validation via `BillingOwnershipGuard`.
