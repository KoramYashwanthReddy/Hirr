# HUSP Module 31 — Evaluation Dataset Specification

## 1. Overview and Design Principles

The canonical benchmark dataset `HUSP_EVAL_DATASET_V1` is a deterministic, version-controlled synthetic evaluation corpus designed for automated relevance benchmarking in HUSP.

Key properties:
- **Version**: `HUSP_EVAL_DATASET_V1`
- **Total Queries**: 7
- **Coverage**: All recruitment domains (Candidate, Job, Company, Document) plus multi-domain Cross-Domain blending.
- **Independence**: Query judgments are formulated independently of strategy implementation details based on user intent and domain relevance criteria.
- **Graded Scale**: Standard 3-point relevance scale:
  - `0 = IRRELEVANT`: Document does not satisfy information need.
  - `1 = PARTIALLY_RELEVANT`: Document satisfies part of the query intent (e.g. adjacent skills or partial role match).
  - `2 = HIGHLY_RELEVANT`: Document completely satisfies information need (exact skills, verified role, exact title match).

---

## 2. Canonical Query Catalog

| Query ID | Domain | Query Text | Target Intent | Expected Top Result | Judged Items |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `CAND_01_JAVA_SPRING` | CANDIDATE | "java spring architect" | Find senior Java/Spring engineering candidate with architect expertise | `candidate:101` (Alice Smith) | `candidate:101` (2), `candidate:102` (1), `candidate:103` (0) |
| `CAND_02_REACT_FRONTEND` | CANDIDATE | "react frontend developer" | Find frontend React specialist | `candidate:104` (David Miller) | `candidate:104` (2), `candidate:105` (1), `candidate:101` (0) |
| `JOB_01_STAFF_BACKEND` | JOB | "staff backend engineer" | High-match staff backend engineering requisitions | `job:201` (Staff Backend Eng) | `job:201` (2), `job:202` (1), `job:203` (0), `job:205` (0) |
| `JOB_02_DATA_PLATFORM` | JOB | "data platform lead" | Senior data platform leadership roles | `job:204` (Data Platform Lead) | `job:204` (2), `job:206` (1), `job:201` (0) |
| `COMP_01_FINTECH` | COMPANY | "apex financial technologies" | Search for primary fintech employer profile | `company:301` (Apex Financial) | `company:301` (2), `company:302` (1), `company:303` (0) |
| `DOC_01_OFFER_POLICY` | DOCUMENT | "recruitment policy guidelines" | Authorized recruitment policy guidelines | `document:401` (Recruitment Policy) | `document:401` (2), `document:402` (1), `document:403` (0), `document:405` (0) |
| `UNIVERSAL_01_CLOUD_INFRA`| CROSS_DOMAIN | "cloud infrastructure kubernetes" | Multi-domain discovery across jobs, companies, candidates, and documents | `job:201` | `job:201` (2), `candidate:101` (2), `company:301` (1), `document:401` (1) |

---

## 3. Evaluation Schema Integrity

All queries adhere to the strict `EvaluationDataset` schema:
```java
public class BenchmarkQuery {
    private String queryId;
    private String queryText;
    private SearchEntityType targetDomain;
    private String description;
    private Map<String, RelevanceGrade> judgments;
    private List<String> expectedTopOrdering;
}
```
- Schema invariants verified via `EvaluationDatasetTest`:
  - Non-null query ID, query text, and judgments.
  - At least one judgment per query with grade > 0.
  - Document IDs are strictly non-blank canonical identifiers (`domain:numericId`).
  - Graded values are within [0, 2].
