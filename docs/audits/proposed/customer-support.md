# Proposed capability audit: customer support and service status

**Status:** Product/operations opportunity. Verify existing superadmin, governance, analytics and incident tooling before adding customer-facing support case management.

## Current capability flow to verify

```mermaid
flowchart LR
    Customer[Customer encounters issue] --> Existing[Current support / admin channel]
    Existing --> Operator[Operator investigates logs and records]
    Operator --> Resolution[Fix or workaround]
```

## Proposed enterprise flow

```mermaid
flowchart LR
    Customer[Customer / tenant admin] --> Ticket[Scoped support case]
    Ticket --> Diagnostics[Redacted diagnostic bundle]
    Diagnostics --> Triage[Priority, owner and SLA]
    Triage --> Incident[Linked incident / service status]
    Incident --> Update[Customer updates and workaround]
    Update --> Resolution[Verified resolution and postmortem]
    Resolution --> Customer
```

## To verify/build

- Provide tenant-scoped tickets, severity, ownership, response SLA, customer-visible status and escalation.
- Generate opt-in diagnostics with secret/PII redaction and time-bounded support access; audit impersonation and data reads.
- Link cases to deployments, incidents, runbooks, service health and public status communications.
- Acceptance: reproduce a production incident from customer report to safe diagnosis, notification and closure without exposing another tenant's data.
