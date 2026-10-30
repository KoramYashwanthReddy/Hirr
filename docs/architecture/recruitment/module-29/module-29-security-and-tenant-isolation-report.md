# Module 29: Security & Tenant Isolation Report

## 1. Multi-Tenant Boundary Enforcement
In HirrApp, company accounts must remain strictly isolated:
- Every recruitment outbox event records `tenantId = String.valueOf(companyId)`.
- The outbox publisher binds `tenantId` into the event headers (`X-Tenant-ID`).
- Downstream microservices and event consumers validate `tenantId` against the processing context before taking any stateful action.
- Cross-tenant data leaks via message routing are physically barred by mandatory tenant ID validation in `ConsumerInbox` and consumer middleware.

## 2. Event Payload Sanitization
Payloads undergo strict sanitization before outbox persistence:
1. **Forbidden Data**:
   - Plaintext passwords, tokens, API keys, or reset codes.
   - Raw identity proof documents, driver licenses, or background check evidence files.
   - Unredacted bank account details or SSN/national ID numbers.
2. **Authorized Payload Data**:
   - Business entity primary keys (`decisionId`, `offerId`, `workflowId`, `applicationId`, `companyId`).
   - Workflow statuses (`APPROVED`, `DELIVERED`, `ACCEPTED`).
   - Timestamps and actor user IDs for accountability.

