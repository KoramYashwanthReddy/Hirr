# Module 69: Competency Framework & Explicit Mappings

## 1. Overview & Governance

In HUSP Module 69, a **competency** is a high-level functional domain capability composed of one or more related technical skills. Rather than treating every related skill as identical or inventing ungrounded fuzzy taxonomies, HirrApp enforces an **evidence-based competency framework**.

### Architectural Constraints
- **Zero Hallucination / Inference**: A competency is satisfied *only* when supported by concrete candidate skill records.
- **Traceability**: Every competency coverage assessment documents the exact contributing canonical skills and candidate IDs that satisfied it.
- **Server Governance**: The framework is governed server-side via `CompetencyTaxonomyRegistry` and cannot be mutated by unauthorized client inputs.

---

## 2. The 7 Canonical Competencies

| Competency ID | Competency Name | Category | Mapped Canonical Skills | Min Skills Required |
| :--- | :--- | :--- | :--- | :---: |
| `COMP_PROG_LANG` | **Core Software Programming** | Technical Competency | Java, Python, TypeScript, JavaScript, C++, C#, Go, Kotlin | 1 |
| `COMP_BACKEND_ENG` | **Backend System Engineering** | Engineering Competency | Spring Boot, Spring Framework, Node.js, Django, FastAPI, Microservices, REST API | 1 |
| `COMP_FRONTEND_ENG` | **Frontend & User Interface Development** | Engineering Competency | React, Angular, Vue.js, HTML5, CSS3, JavaScript, TypeScript | 1 |
| `COMP_DATA_ARCH` | **Database & Data Architecture** | Data Competency | PostgreSQL, MySQL, MongoDB, Redis, SQL | 1 |
| `COMP_DEVOPS_CLOUD`| **Cloud Platforms & DevOps** | Infrastructure Competency | Docker, Kubernetes, AWS, Google Cloud, Microsoft Azure, CI/CD | 1 |
| `COMP_EVENT_STREAMING` | **Event Streaming & Messaging** | Architecture Competency | Apache Kafka, Microservices | 1 |
| `COMP_API_INTEG` | **API & Integration Architecture** | Architecture Competency | REST API, GraphQL, Microservices | 1 |

---

## 3. Evidence Mapping & Provenance

When evaluating candidate $C$ with recorded skills:
```
Raw Candidate Skill: "spring boot development"
       |
       v  (Module 66: SkillTaxonomyRegistry)
Canonical Skill: "Spring Boot"
       |
       v  (Module 69: CompetencyTaxonomyRegistry)
Mapped Competency: "Backend System Engineering" (COMP_BACKEND_ENG)
```

### Traceability Contract
The returned `CompetencyCoverageDto` provides complete auditing:
- `satisfied`: Boolean indicating if at least one candidate in the cohort met the minimum skill threshold.
- `candidatesCovering`: Array of candidate IDs who provided qualifying evidence.
- `contributingSkills`: Specific canonical skills found in the profiles that satisfied the competency.
- `missingSkills`: Defined canonical skills within the competency that were not evidenced by any candidate in the cohort.

---

## 4. Multi-Skill Contribution & Complementarity Rules

1. **Multiple Skills Contributing to a Single Competency**:
   A candidate possessing both `PostgreSQL` and `Redis` contributes multiple supporting data points to `COMP_DATA_ARCH` without double-counting the competency itself.
2. **Disjoint Competency Complementarity**:
   Two skills are defined as **complementary** if and only if their mapped competency sets are disjoint. For example:
   - Candidate A brings `Spring Boot` (`COMP_BACKEND_ENG`).
   - Candidate B brings `React` (`COMP_FRONTEND_ENG`).
   - Because `COMP_BACKEND_ENG` $\cap$ `COMP_FRONTEND_ENG` $= \emptyset$, these skills represent mutually reinforcing, complementary competencies for team composition.

