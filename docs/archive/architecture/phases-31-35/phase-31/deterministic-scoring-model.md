# Module 31 — Deterministic Relevance Scoring Model

## 1. Overview and Scoring Philosophy

HirrApp strictly rejects black-box scoring algorithms, non-deterministic machine learning models, and embedding vector distances. In contrast, Module 31 employs a **deterministic, weighted, multi-factor scoring model** where:
1. Every score is bounded in `[0.0, 100.0]`.
2. Every sub-component has a transparent mathematical formulation.
3. Every score is stamped with a versioned scoring policy identifier: `v1.0-deterministic`.
4. The exact same inputs and policy version produce identical results down to the decimal point across any execution environment.

---

## 2. Factor Weights & Mathematical Formulation

The scoring model evaluates compatibility across 5 distinct dimensions totaling 100 maximum points:

| Dimension | Max Points | Weight | Mathematical Formulation | Explanation |
| :--- | :---: | :---: | :--- | :--- |
| **Required Skills** | 40.0 | 40% | $S_{req} = \min\left(40.0, \frac{|M_{req}|}{|R_{req}|} \times 40.0\right)$ | Proportion of mandatory skills possessed by the candidate. If $|R_{req}| = 0$, $S_{req} = 40.0$. |
| **Preferred Skills** | 20.0 | 20% | $S_{pref} = \min\left(20.0, \frac{|M_{pref}|}{|R_{pref}|} \times 20.0\right)$ | Proportion of bonus/preferred skills possessed. If $|R_{pref}| = 0$, $S_{pref} = 20.0$. |
| **Experience Range** | 20.0 | 20% | $S_{exp} = \begin{cases} 20.0 & \text{if } E_{cand} \ge E_{req} \\ \frac{E_{cand}}{E_{req}} \times 20.0 & \text{if } E_{cand} < E_{req} \end{cases}$ | Evaluates candidate experience years against job minimum. Scaled linearly if under-qualified. |
| **Location & Work-Mode** | 10.0 | 10% | $S_{loc\_wm} = S_{wm} (5.0) + S_{loc} (5.0)$ | 5 pts for work-mode match (Remote, Hybrid, On-site); 5 pts for location match. Remote jobs award full 10.0 pts. |
| **Employment Type** | 10.0 | 10% | $S_{emp} = \begin{cases} 10.0 & \text{if candidate matches job type or is ANY} \\ 0.0 & \text{otherwise} \end{cases}$ | Matches Full-Time, Part-Time, Contract, or Internship preferences. |

### Final Bounded Score
$$\text{Total Score} = \min\left(100.0, \max\left(0.0, S_{req} + S_{pref} + S_{exp} + S_{loc\_wm} + S_{emp}\right)\right)$$

All scores are rounded to 1 decimal place using `BigDecimal` `RoundingMode.HALF_UP`.

---

## 3. Explicit Synonym Normalization Dictionary

To prevent false negatives due to minor spelling or formatting variations, skills are normalized via an explicit, version-controlled synonym dictionary. No vector embeddings are used:

| Canonical Skill | Verified Synonyms & Aliases |
| :--- | :--- |
| `java` | `core java`, `java se`, `java ee`, `java 21`, `java 17`, `java 11`, `java 8` |
| `spring boot` | `springboot`, `spring-boot`, `spring framework`, `spring` |
| `react` | `reactjs`, `react.js`, `react js` |
| `angular` | `angularjs`, `angular.js`, `angular 2+` |
| `vue` | `vuejs`, `vue.js`, `vue 3` |
| `node.js` | `nodejs`, `node js`, `node` |
| `postgresql` | `postgres`, `psql`, `postgre sql` |
| `kubernetes` | `k8s` |
| `docker` | `containerization`, `containers` |
| `aws` | `amazon web services`, `amazon cloud` |
| `gcp` | `google cloud platform`, `google cloud` |
| `azure` | `microsoft azure` |
| `typescript` | `ts` |
| `javascript` | `js`, `ecmascript` |
| `rest api` | `rest`, `restful`, `restful api`, `web api` |
| `python` | `python3`, `python 3` |
| `ci/cd` | `cicd`, `ci-cd`, `continuous integration`, `continuous deployment` |
| `sql` | `structured query language`, `relational database`, `rdbms` |
| `microservices`| `microservice architecture`, `distributed systems` |
| `kafka` | `apache kafka` |
| `redis` | `redis cache` |
| `mongodb` | `mongo`, `nosql` |

---

## 4. Mandatory Eligibility vs. Soft Relevance

A high relevance score does **not** override mandatory job eligibility constraints:
- **Eligibility Rule**: A candidate is flagged as `eligible = true` if and only if they possess at least 50% of the mandatory required skills. If $|M_{req}| < \frac{|R_{req}|}{2}$, the candidate is flagged as `eligible = false`, regardless of bonus points accrued in preferred skills or location.
- **No Hiring Predictions**: Relevance scores reflect purely profile and criteria overlap. They are explicitly never presented or interpreted as probabilities of hiring success.

