# Module 68: Candidate Match Explanation — Freshness & Staleness

## 1. Freshness Principles

In dynamic recruitment environments, candidate profiles and job requisitions frequently change:
- A candidate adds a newly acquired certification or completes a degree.
- A candidate updates employment history with new responsibilities or skills.
- A hiring manager revises a job requisition, modifying required skills or relaxing experience minimums.

Because the match score and eligibility verdict directly influence hiring pipelines, **evaluations must never serve stale or obsolete determinations**.

---

## 2. Staleness Detection & Invalidation Model

### 2.1 Timestamps & Invalidation Vectors
Every evaluation result is tied to three critical timestamps:
1. `candidateUpdatedAt`: Last modification timestamp of the candidate profile.
2. `jobUpdatedAt`: Last modification timestamp of the job requisition.
3. `evaluatedAt`: Timestamp when the match explanation was computed.

### 2.2 Freshness Invariant
An evaluation result is valid if and only if:
$$\text{evaluatedAt} \ge \max(\text{candidateUpdatedAt}, \text{jobUpdatedAt})$$

If either the candidate profile or the job requisition has an `updatedAt` greater than `evaluatedAt`, the cached evaluation is declared **stale** and must be recomputed on-demand.

---

## 3. Real-Time Deterministic Execution vs. Caching

Because `MatchExplanationScoringEngine` is pure, in-memory, and stateless with sub-millisecond calculation times:
- Single candidate evaluations (`POST /evaluate`) are computed on-demand from authoritative projection snapshots, avoiding stale cache artifacts altogether.
- For batch searches and candidate list views, evaluations are ephemeral or cached in Redis with a maximum 15-minute TTL, keyed by:
  `husp:match:{tenantId}:{jobId}:{candidateId}:{candidateVersion}:{jobVersion}`
- Modifying either candidate or job increments their entity version, rendering previous cache keys inert.

