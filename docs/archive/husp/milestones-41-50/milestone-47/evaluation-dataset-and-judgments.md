# HUSP Module 47 — Evaluation Dataset and Relevance Judgments

## 1. Executive Summary

This deliverable documents the deterministic, privacy-safe synthetic evaluation dataset and relevance judgments implemented in `SearchQualityEvaluationDataset` (`HUSP_QUALITY_EVAL_V47`).

No real production data, candidate personal identifiable information (PII), or confidential employer records are used. All queries, candidate profiles, job requisitions, and company profiles are constructed from clean synthetic fixtures with human-authored relevance grades.

---

## 2. Relevance Grade Scale

Relevance judgments are assigned using an explicit four-point ordinal grading scale defined in `RelevanceGrade`:

| Grade | Numeric Value | Label | Semantic Meaning in Recruitment Search |
| :---: | :---: | :--- | :--- |
| **3** | 3 | `HIGHLY_RELEVANT` | Perfect or near-perfect match: exact title, primary core technical skills, and target seniority. |
| **2** | 2 | `RELEVANT` | Strong match: matches primary domain and several key attributes, suitable candidate or requisition. |
| **1** | 1 | `PARTIALLY_RELEVANT` | Broad or related match: related technical stack or adjacent discipline. |
| **0** | 0 | `IRRELEVANT` | Non-matching or negative control: unrelated discipline or explicitly excluded record. |

---

## 3. Query Corpus and Ground-Truth Judgments

| Query ID | Target Domain | Query Text | Judged Document IDs & Grades | Expected Top Ordering | Rationale & Exclusion Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Q01** | `JOB` | "Staff Backend Engineer" | `job:201` (3), `job:202` (1), `job:203` (0) | `job:201`, `job:202` | Exact title match for Staff Backend. Job 203 (Marketing) must be excluded. |
| **Q02** | `JOB` | "Data Platform Lead" | `job:204` (3), `job:206` (1), `job:201` (0) | `job:204`, `job:206` | Exact title match for Data Platform Lead. Job 201 (Backend) is irrelevant. |
| **Q03** | `CANDIDATE` | "Java Spring Architect" | `candidate:101` (3), `candidate:102` (1), `candidate:103` (0) | `candidate:101`, `candidate:102` | Senior Java/Spring architect candidate. Candidate 103 (Graphic Design) excluded. |
| **Q04** | `CANDIDATE` | "React Frontend Developer" | `candidate:104` (3), `candidate:105` (1), `candidate:101` (0) | `candidate:104`, `candidate:105` | Frontend React specialist. Candidate 101 (Java backend) is irrelevant. |
| **Q05** | `COMPANY` | "Apex Financial Technologies" | `company:301` (3), `company:302` (1), `company:303` (0) | `company:301`, `company:302` | Exact brand search. Company 303 (Logistics) is irrelevant. |
| **Q06** | `DOCUMENT` | "Recruitment Policy Guidelines" | `document:401` (3), `document:402` (1), `document:403` (0) | `document:401`, `document:402` | Authorized policy document. Document 403 (Invoices) is irrelevant. |
| **Q07** | `JOB` | "Kubernetes Cloud Infrastructure" | `job:201` (3), `job:204` (1) | `job:201`, `job:204` | Multi-skill infrastructure match across title and skills list. |
| **Q08** | `JOB` | "Stff Backnd Enginr" | `job:201` (3), `job:202` (1) | `job:201`, `job:202` | Typographical error with recovery matching backend engineering. |
| **Q09** | `JOB` | "Astronaut Quantum Marine Biologist 9999" | None (Empty) | Empty | Negative control: out-of-vocabulary query returning 0 results safely. |
| **Q10** | `UNIVERSAL` | "Cloud Engineering" | `job:201` (3), `company:301` (3), `candidate:101` (3) | `job:201`, `company:301`, `candidate:101` | Cross-domain universal match returning balanced blend across entity types. |

---

## 4. Dataset Maintenance and Reproducibility

* **Deterministic Identifiers**: All synthetic entities use fixed numeric IDs (`job:201`, `company:301`, `candidate:101`, `document:401`).
* **Fixture Isolation**: Seeded programmatically inside `@BeforeEach` methods; tests do not mutate shared global state.
* **Separation from Production**: Fixtures are defined strictly in test sources (`src/test/java`) and are never packaged into production JAR artifacts.

