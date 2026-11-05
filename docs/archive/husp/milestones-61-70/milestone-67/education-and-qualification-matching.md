# Module 67: Educational Qualification Matching and Equivalencies

## 1. Academic Hierarchy & Tiers

The `QualificationTaxonomyRegistry` defines an explicit hierarchy of academic qualification tiers:

| Rank | Tier | Canonical Degree Aliases |
| :---: | :--- | :--- |
| **6** | `DOCTORATE` | Ph.D., D.Phil, MD, Ed.D, Doctorate, Doctor of Philosophy |
| **5** | `MASTERS` | M.S., Master of Science, M.Tech, M.E., MCA, MBA, M.A., M.Sc |
| **4** | `BACHELORS` | B.S., Bachelor of Science, B.Tech, B.E., BCA, B.A., BBA, B.Com, Undergraduate |
| **3** | `ASSOCIATES` | A.A., A.S., Associate Degree, Associate of Science |
| **2** | `DIPLOMA` | Polytechnic Diploma, Vocational Certificate, HND, Post-Graduate Diploma |
| **1** | `HIGH_SCHOOL`| Secondary School, Higher Secondary, 12th Grade, 10th Grade, GED, SSLC, CBSE |
| **0** | `NONE` / `OTHER` | No degree or unclassified education record |

A candidate qualification satisfies a requirement if:
$$\text{Rank}(\text{Candidate Qualification}) \ge \text{Rank}(\text{Required Qualification})$$

---

## 2. Controlled Field-of-Study Equivalencies

Naively requiring an exact string match for fields of study leads to false rejections (e.g. rejecting a candidate with a "Computer Engineering" degree for a role specifying "Computer Science").

Module 67 defines server-governed, approved equivalency clusters:
1. **Computer Science Cluster**:
   - `computer science` $\equiv$ `computer engineering` $\equiv$ `information technology` $\equiv$ `software engineering` $\equiv$ `computer science and engineering` $\equiv$ `information science`
2. **Electronics & Electrical Cluster**:
   - `electrical engineering` $\equiv$ `electronics engineering` $\equiv$ `electronics and communication engineering` $\equiv$ `electrical and electronics engineering`
3. **Data Science & Mathematics Cluster**:
   - `data science` $\equiv$ `statistics` $\equiv$ `applied mathematics` $\equiv$ `mathematics and computing`

Equivalencies are applied only when explicitly allowed by job configuration (`allowEquivalentQualifications = true`).

---

## 3. Qualification Match Outcomes

- **`QUALIFICATION_MET`**: Candidate possesses a degree at or above required tier in an exact or approved equivalent field.
- **`QUALIFICATION_NOT_MET`**: Candidate degree is below required tier (e.g. High School for a Bachelor's role).
- **`QUALIFICATION_PARTIAL`**: Degree tier is met, but field of study is outside the approved equivalency cluster.
- **`QUALIFICATION_UNVERIFIED`**: Candidate lists the degree, but external document verification is missing where mandated.
- **`QUALIFICATION_NOT_PROVIDED`**: Candidate profile contains zero educational background records.
- **`NOT_EVALUATED`**: Requisition has no educational requirement.

