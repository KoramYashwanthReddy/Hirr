# Proposed capability audit: consent-based talent CRM

**Status:** Conditional product capability. Candidate, follow, referral, search and recommendation packages may overlap; map their current data ownership first.

## Current capability flow to verify

```mermaid
flowchart LR
    Recruiter[Recruiter] --> Search[Candidate search]
    Search --> Profile[Candidate profile]
    Profile --> Pipeline[Job/requisition pipeline]
```

## Proposed enterprise flow

```mermaid
flowchart LR
    Source[Licensed source / candidate consent] --> Profile[Unified talent profile]
    Profile --> Pool[Scoped talent pool / project]
    Pool --> Engagement[Tasks, notes and consent-aware outreach]
    Engagement --> Response[Candidate response / opt-out]
    Response --> Refresh[Profile freshness and retention check]
    Refresh --> Pool
```

## To verify/build

- Define source provenance, collection purpose, consent state, expiration and deletion across pooled profiles.
- Support recruiter projects, shortlists, notes, tasks, reminders and duplicate resolution with team/tenant sharing policy.
- Apply outreach quotas, opt-out/suppression, privacy visibility and fair use controls.
- Acceptance: demonstrate lawful sourced data, consent withdrawal propagation, profile freshness, recruiter collaboration and measurable response conversion.
