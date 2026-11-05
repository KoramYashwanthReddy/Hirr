# Module 69: Shared, Unique, and Complementary Matching Logic

## 1. Set-Theoretic Comparison Framework

The comparison of $K$ candidate skill sets ($2 \le K \le 10$) is modeled deterministically using discrete set theory.

Let $S_i$ be the set of canonical skills evidenced by candidate $i \in \{1, \dots, K\}$.
Let $U = \bigcup_{i=1}^K S_i$ be the universe of all distinct canonical skills across the cohort.

---

## 2. Skill Classification Categories

### 2.1 Shared Across All Candidates (`sharedAllSkills`)
A skill $s \in U$ is classified as **Shared Across All** if and only if it is present in the intersection of all candidate skill sets:
$$s \in \bigcap_{i=1}^K S_i \iff \forall i \in \{1, \dots, K\}, s \in S_i$$
- Status: `CrossProfileComparisonStatus.SHARED`
- Rationale: Represents common baseline competencies possessed by the entire cohort (e.g. all candidates know `Java` and `Spring Boot`).

### 2.2 Shared Subsets (`sharedSubsetSkills`)
A skill $s \in U$ is classified as a **Shared Subset** if it is possessed by at least 2 candidates but fewer than $K$ candidates:
$$s \in \left(\bigcup_{i \ne j} (S_i \cap S_j)\right) \setminus \left(\bigcap_{i=1}^K S_i\right)$$
- Status: `CrossProfileComparisonStatus.SHARED`
- Rationale: Represents overlapping skills within specific subsets of candidates (e.g. 2 of 3 candidates know `PostgreSQL`).

### 2.3 Unique Skills (`uniqueSkillsByCandidate`)
A skill $s \in U$ is classified as **Unique to Candidate $i$** if it is possessed by candidate $i$ and absent from all other $K-1$ candidates:
$$s \in S_i \setminus \left(\bigcup_{j \ne i} S_j\right)$$
- Status: `CrossProfileComparisonStatus.UNIQUE`
- Rationale: Highlights distinct, differentiating strengths that individual candidates bring to a recruitment team.

### 2.4 Complementary Capabilities (`complementarySkills`)
A unique skill $s \in \text{Unique}(i)$ is classified as **Complementary** if it satisfies a functional competency that is non-overlapping with the competencies possessed by other candidates in the cohort:
$$\text{Competencies}(s) \cap \left(\bigcup_{j \ne i} \text{Competencies}(S_j)\right) = \emptyset$$
- Status: `CrossProfileComparisonStatus.COMPLEMENTARY`
- Rationale: Identifies cross-functional synergy (e.g., Candidate A brings core Database skills, Candidate B brings Frontend skills, Candidate C brings DevOps skills).

---

## 3. Discrete Status Distinctions

In accordance with strict platform governance, the engine distinguishes among four non-match conditions:

| Status Code | Meaning | Context |
| :--- | :--- | :--- |
| `MISSING` | Required by target requisition or requested competency set, but not evidenced in candidate profile. | Job or target comparison |
| `NOT_RECORDED` | Specific attribute was completely omitted from the candidate profile records. | Profile completeness audit |
| `UNRECOGNIZED` | Skill token is entered on profile but does not exist in canonical taxonomy. | User self-reported skill |
| `NOT_EVALUATED` | Dimension or skill was outside the scope of the comparison request. | Filtered comparison |

---

## 4. Quantitative Metrics & Formulas

All calculations separate raw counts from normalized percentages:

1. **Shared Skill Coverage Percentage**:
   $$\text{SharedSkillCoveragePercent} = \frac{|\text{SharedAll}| + |\text{SharedSubset}|}{|U|} \times 100$$
2. **Competency Coverage Percentage**:
   $$\text{CompetencyCoveragePercent} = \frac{|\text{Satisfied Competencies}|}{|\text{Total Target Competencies}|} \times 100$$
3. **Non-Equivalence Rule**:
   A high shared skill coverage percentage indicates similarity between candidates; it **does NOT** represent candidate suitability, proficiency, or hiring probability.

