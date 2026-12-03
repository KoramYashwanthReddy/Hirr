# Module 38 policy governance

This module establishes a fail-closed policy-governance lifecycle above the Module 36 registry and Module 37 evaluator. It does not make a draft or a published policy an enforcement authority; an activation must be explicitly authorized, and the evaluator remains responsible for enforcement integration.

```mermaid
flowchart LR
  D[Authorized draft] --> V[Validated immutable version]
  V --> A[Independent digest-bound approval]
  A --> P[Published immutable release manifest]
  P --> X[Explicit authorized activation]
  X --> E[Existing evaluator / enforcement adapter]
  D -. never evaluated .-> E
```

## Implemented invariants

- SHA-256 digests cover the canonical policy definition, including ownership scope, targets, conditions, obligations, lifecycle, and revision.
- Draft updates require the expected revision; withdrawn drafts cannot be submitted.
- Company policies are tenant-bound and platform policies require a platform administrator.
- Validation evidence, approval decisions, and releases bind to the exact version digest.
- The author cannot provide the independent approval. A duplicate approver cannot bypass the requirement, and expired or invalidated approvals cannot publish a version.
- Release activation only accepts an internally published release and rechecks all selected versions and approvals.

`V1_13__policy_governance_lifecycle.sql` supplies PostgreSQL tables for drafts, immutable version snapshots, approvals, and release manifests. Its partial unique index allows one active release per scope.

## Current boundary

The repository did not contain a persisted Module 36 policy registry or a production enforcement adapter. The lifecycle core is therefore intentionally isolated from request routing and never grants access by itself. Wiring it to the authoritative IAM permission registry, transactional outbox, Redis invalidation, and frontend routes remains required before declaring full production activation readiness.

## Verification

The focused lifecycle sources were compiled directly with Java 21 on 2026-12-01. A full Maven test attempt began compiling the repository's complete 10k-source tree but did not reach Surefire within the available execution window; no Maven test result is claimed.
