# HUSP Module 29 — Diversification Policy Report

## 1. Architectural Purpose and Guarantees

Diversification in HirrApp HUSP reduces repetitive clustering and prevents single-domain or single-employer starvation in universal search without compromising relevance or determinism.

* **No Dropped Hits**: Diversification is 100% lossless. Every input candidate hit is preserved in the blended list.
* **Deterministic Reordering**: Implemented via greedy selection with a bounded lookahead window (`MAX_LOOKAHEAD_WINDOW = 6`). No random generators or non-deterministic data structures are utilized.
* **User Intent Preservation**: Diversification is disabled when user intent explicitly dictates an exact ordering.

---

## 2. Guard Rules (When Diversification is Skipped)

Diversification is automatically bypassed under any of the following conditions:
1. **Single-Domain Query (`SINGLE_DOMAIN_SEARCH`)**:
   If the user searches only one domain (e.g. `entityTypes: ["job"]`), cross-domain diversification does not apply. Domain-specific relevance ranking is preserved 100%.
2. **Explicit User Sort (`EXPLICIT_NON_RELEVANCE_SORT`)**:
   If the user specifies an explicit non-relevance sort (e.g. `date_desc`, `title_asc`, `salary_desc`), diversification is bypassed to honor the user's requested ordering.
3. **Insufficient Results (`INSUFFICIENT_ITEMS`)**:
   If total candidate hits $\le 2$, diversification is unnecessary and skipped.

---

## 3. Active Diversification Rules (Multi-Domain Relevance Search)

When active, `CrossDomainDiversifier` enforces two deterministic dampening constraints:

### 3.1 Domain Burst Limit (`MAX_CONSECUTIVE_PER_DOMAIN = 2`)
* Prevents any single domain (e.g. `JOB`) from occupying more than two consecutive positions in `blendedResults`.
* If a 3rd consecutive item from the same domain appears, the engine inspects the lookahead window for the next eligible hit from an alternative domain (e.g. `COMPANY`, `CANDIDATE`, `DOCUMENT`) and promotes it.

### 3.2 Organization Repetition Dampening (`MAX_CONSECUTIVE_PER_ORGANIZATION = 1`)
* In recruitment search, employers frequently post dozens of jobs simultaneously.
* Prevents multiple postings from the exact same employer (e.g., consecutive jobs with `subtitle = "Acme Corp"`) from appearing back-to-back.
* If a job from an organization was just scheduled, subsequent jobs from the same organization are deferred in favor of a job from an alternative employer or an alternative domain.

