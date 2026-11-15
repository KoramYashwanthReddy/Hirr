# Module 95: Automation Monitoring, Execution History & Failure Investigation — Implementation Map

## 1. Module Identity & Boundaries
- **Product:** HirrApp Enterprise Support System
- **Phase:** Phase 19 — Automation, Notifications & Integrations (Final Phase Module)
- **Module:** 95 of 120
- **Primary Objective:** Provide unified execution observability, timeline reconstruction, cross-module correlation, failure categorization, persistent investigation tracking, and delegated recovery without duplicating underlying engines.

## 2. Source Adapters
1. **WorkflowAutomationSourceAdapter**
   - Source: Module 91 (`AutomationExecutionEntity`, `AutomationActionExecutionEntity`)
   - Normalization: `COMPLETED` -> `SUCCEEDED`, `FAILED`/`COMPLETED_WITH_ERRORS` -> `FAILED`
2. **BackgroundJobSourceAdapter**
   - Source: Module 93 (`BackgroundJobEntity`, `JobExecutionHistoryEntity`)
   - Normalization: `PROCESSING` -> `RUNNING`, `RETRY_WAIT` -> `RETRYING`, `DEAD_LETTERED` -> `DEAD_LETTERED`, `SUCCEEDED` -> `SUCCEEDED`
   - Delegated Recovery: Invokes Module 93 `BackgroundJobRecoveryService.requeueDeadLetterJob(...)`
3. **NotificationDeliverySourceAdapter**
   - Source: Module 92 (`NotificationDeliveryEntity`, `NotificationRecordEntity`)
   - Normalization: `DELIVERED` -> `SUCCEEDED`, `FAILED` -> `FAILED`, `SUPPRESSED` -> `CANCELLED`
4. **WebhookDeliverySourceAdapter**
   - Source: Module 94 (`WebhookDeliveryEntity`)
   - Normalization: `SUCCEEDED` -> `SUCCEEDED`, `RETRY_WAIT` -> `RETRYING`, `FAILED` -> `FAILED`, `QUEUED` -> `PENDING`
   - Delegated Recovery: Invokes Module 94 `WebhookDeliveryService.replayDelivery(...)`

## 3. Database Migration (`V295_9`)
- `support_automation_investigations`: Root investigation record storing source references, correlation ID, failure taxonomy, symptoms, suspected cause, confirmed root cause, remediation, and resolution metadata.
- `support_investigation_notes`: Append-only investigation findings, diagnostic dumps, and notes.
- `support_investigation_audit_events`: Tamper-evident mutation logs.

## 4. Security & Governance
- **Auditor Zero-Mutation Guard**: `ROLE_SUPPORT_AUDITOR` is strictly read-only on all investigation creations, notes additions, updates, resolution, and recovery actions.
- **Tenant Scoping**: All cross-module queries filter by authenticated tenant ID when present.
- **Diagnostic Protection**: Safe summaries exposed by default; full diagnostics require authorized role.

