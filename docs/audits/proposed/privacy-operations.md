# Proposed capability audit: privacy operations

**Status:** Conditional cross-domain capability. Existing candidate, company, referral and billing code may already expose privacy operations; map those before adding a duplicate workflow.

## Current capability flow to verify

```mermaid
flowchart LR
    Request[User request] --> Domain[Feature-specific privacy endpoint/policy]
    Domain --> Data[Owning domain data]
    Domain -. propagation uncertain .-> Other[Search, cache, files, provider, backup]
```

## Proposed enterprise flow

```mermaid
flowchart LR
    Subject[Verified requester] --> Case[Privacy request case + legal basis]
    Case --> Discover[Find records across owned domains]
    Discover --> Review[Legal hold / exception / approval]
    Review --> Execute[Export, correct, restrict or erase]
    Execute --> Dependents[Search, cache, files, events, providers]
    Dependents --> Verify[Completion checks and evidence]
    Verify --> Subject[Status and secure result]
    Verify --> Audit[Retention-safe audit record]
```

## To verify/build

- Define request types, identity proof, scope, due dates, legal holds, exception approval, status and escalation.
- Orchestrate export/deletion across canonical records, derived profiles, search indexes, caches, files, messages, integrations, analytics and backup expiry.
- Make operations idempotent, resumable and auditable without retaining deleted payloads in logs/events.
- Secure exports with encryption, expiry, cancellation, size limits, access audit and cleanup.
- Acceptance: reconcile an end-to-end test subject across all stores and document residual retention dictated by backups/legal holds.
