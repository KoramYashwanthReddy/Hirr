# Proposed capability audit: customer data portability and audit export

**Status:** Conditional enterprise capability; individual export/privacy endpoints may exist in current feature packages.

## Current capability flow to verify

```mermaid
flowchart LR
    User[Authorized user/admin] --> Feature[Feature-specific export endpoint]
    Feature --> Query[Domain query]
    Query --> File[Generated response or archive]
```

## Proposed enterprise flow

```mermaid
flowchart LR
    Request[Scoped export request] --> Auth[Requester and tenant verification]
    Auth --> Plan[Async export plan and data inventory]
    Plan --> Gather[Domain-owned datasets and audit records]
    Gather --> Redact[Policy, PII and secret redaction]
    Redact --> Encrypt[Encrypted expiring archive]
    Encrypt --> Notice[Audited secure download notice]
    Notice --> Cleanup[Expiry, cancellation and verified deletion]
```

## To verify/build

- Specify supported export formats, scope, authorization, redaction, size, freshness and SLA.
- Produce asynchronous progress and resumable jobs; avoid long synchronous database scans.
- Encrypt archives, use short-lived download access, audit downloads and clean artifacts on completion/expiry.
- Acceptance: validate tenant isolation, partial failure, cancellation, expiry, archive integrity and deletion of the generated copy.
