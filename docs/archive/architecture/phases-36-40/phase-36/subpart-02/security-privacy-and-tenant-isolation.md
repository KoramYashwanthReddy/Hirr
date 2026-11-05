# Module 36 — Security, Privacy & Tenant Isolation

## 1. Overview

In multi-tenant SaaS platforms, messaging queues process sensitive candidate PII (resumes, emails, phone numbers) and enterprise credentials (API keys, webhook tokens). Module 36 enforces stringent tenant boundaries, cryptographic security, and automated redaction.

---

## 2. Multi-Tenant Queue Isolation

1. **Tenant Scoping**:
   - Every `OutboxEvent`, `ConsumerInboxEntity`, and `DeadLetterMessageEntity` includes a mandatory `tenantId` column.
   - Database indexes (`idx_dlq_tenant_time`, `idx_consumer_inbox_tenant`) optimize tenant-scoped queries.
   - When a Super Admin searches or reconciles events, queries can be bounded to a specific `tenantId` to prevent cross-tenant data leakage.

2. **Privileged Access Control**:
   - All management endpoints under `/api/v1/admin/messaging/**` and `/api/super-admin/messaging/**` require `@PreAuthorize("hasRole('SUPER_ADMIN')")`.
   - Regular recruiters, hiring managers, and tenant admins have zero access to dead-letter messages or backpressure controls.

---

## 3. PII & Secret Redaction (SensitiveDataRedactor)

Before any message payload or stack trace is written to `dead_letter_messages` or displayed in the Super Admin UI, it passes through `SensitiveDataRedactor`:
- Passwords, API tokens, JWTs, and bearer headers are replaced with `[REDACTED]`.
- Candidate phone numbers, email addresses, and credit card numbers are masked.
- If payload previews exceed 2000 characters, they are safely truncated to prevent buffer overflow attacks.

