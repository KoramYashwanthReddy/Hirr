# HUSP Module 31 — Benchmark Scope & Ranking Behaviors

## 1. Scope and Boundary Definition

Module 31 provides an automated, regression-resistant, metric-driven evaluation harness for all relevance ranking capabilities in the Hirr Unified Search Platform (HUSP).

The evaluation scope includes:
1. **Candidate Relevance Ranking (Module 26)**:
   - Freshness decay, profile completion, verification badge boost, skill coverage, activity recency, and experience alignment.
2. **Job Relevance Ranking (Module 27)**:
   - Title exact/prefix matching, skill overlap, location proximity, employment type filtering, posting age decay, and featured tier boost.
3. **Company Relevance Ranking (Module 28)**:
   - Name match, verification badge, active job count, follower volume, and tier boost.
4. **Recruitment Document Relevance Ranking (Module 28)**:
   - Document title match, category relevance, access authorization boundaries, and download/view engagement signals.
5. **Cross-Domain Orchestration & Diversification (Module 29)**:
   - Cross-domain score normalization (min-max/z-score), domain priority weighting, domain burst dampening (max consecutive hits penalty), and cross-domain deduplication.
6. **Ranking Configuration & Feature Management (Module 30)**:
   - Dynamic weight updates, domain-level ranking kill switches (`candidate-ranking-enabled`, `job-ranking-enabled`, etc.), diversification toggles, and deduplication toggles.

### Out of Scope
- Search autocomplete, typeahead suggestion trees, and keystroke prediction (strictly assigned to Module 32).
- Candidate-job bi-directional matching models (assigned to Module 33).
- Personalized ranking and user search behavior feedback loops (assigned to Module 34).
- Production click-through tracking and online A/B testing infrastructure (Phase 6).

---

## 2. Inventory of Evaluated Ranking Behaviors

| Behavior ID | Domain | Feature / Signal | Expected Behavior Under Test |
| :--- | :--- | :--- | :--- |
| `BEH-CAND-01` | Candidate | Title / Skill Exact Match | Candidate with exact target skills ("Java", "Spring Boot", "Microservices") ranks ahead of candidate with disjoint skills. |
| `BEH-CAND-02` | Candidate | Profile Verification Boost | Verified candidates receive configured boost multiplier over unverified peers. |
| `BEH-JOB-01` | Job | Title Exact vs Prefix Match | Exact title match ("Senior Java Developer") scores higher than partial or fuzzy title match. |
| `BEH-JOB-02` | Job | Skill Coverage & Freshness | Recent job posting with high skill match outranks older posting with partial match. |
| `BEH-COMP-01` | Company | Company Name & Verified Status | Exact company name match with verified badge ranks #1 in company domain. |
| `BEH-DOC-01` | Document | Document Title & Category | Exact title match in targeted policy category outranks unrelated documents. |
| `BEH-CROSS-01` | Cross-Domain | Domain Diversity Blending | Blended result prevents domain starvation; burst dampening prevents mono-domain monopolization. |
| `BEH-CROSS-02` | Cross-Domain | Deduplication | Duplicate hits across domains or indexes are deduplicated based on canonical ID. |
| `BEH-CONFIG-01` | Configuration | Domain Kill Switch | Disabling `candidate-ranking-enabled` falls back gracefully, preserving baseline OpenSearch score. |
| `BEH-CONFIG-02` | Configuration | Deduplication Toggle | Disabling `cross-domain-deduplication-enabled` retains duplicate entries without throwing errors. |

