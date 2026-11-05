# Module 66: Proficiency and Experience Comparison

## 1. Overview and Rationale

A binary "has skill" check is insufficient for senior hiring. A job may demand a Senior Architect with 7+ years in Java, while an applicant may only have 1 year as an intern. Module 66 compares candidate recorded experience and skill proficiency against job requisitions.

---

## 2. Proficiency Comparison Logic

The engine compares candidate proficiency against required proficiency using standard recruitment tiers:
$$\text{BEGINNER} < \text{INTERMEDIATE} < \text{ADVANCED} < \text{EXPERT}$$

### Status Codes
- `MEETS_REQUIREMENT`: Candidate proficiency matches the required tier.
- `EXCEEDS_REQUIREMENT`: Candidate proficiency tier is higher than requested (e.g. `EXPERT` vs `INTERMEDIATE`).
- `BELOW_REQUIREMENT`: Candidate proficiency tier is lower than requested (e.g. `BEGINNER` vs `ADVANCED`).
- `NOT_SPECIFIED`: Either the job or candidate did not specify proficiency.
- `INSUFFICIENT_EVIDENCE`: Candidate profile contains skills without confirmed proficiency metadata.

---

## 3. Experience Years Comparison Logic

When a job requirement specifies minimum years of experience ($Y_{req}$) and candidate profile or skill specifies years of experience ($Y_{cand}$):

$$Comparison = \begin{cases}
\text{NOT\_SPECIFIED}, & \text{if } Y_{req} \le 0 \text{ or } Y_{cand} \le 0 \\
\text{EXCEEDS\_REQUIREMENT}, & \text{if } Y_{cand} \ge (Y_{req} + 2.0) \\
\text{MEETS\_REQUIREMENT}, & \text{if } Y_{req} \le Y_{cand} < (Y_{req} + 2.0) \\
\text{BELOW\_REQUIREMENT}, & \text{if } Y_{cand} < Y_{req}
\end{cases}$$

### Example
- Job demands 3 years in `Java`.
  - Candidate with 5.5 years $\rightarrow$ `EXCEEDS_REQUIREMENT` (+2.5 years above min).
  - Candidate with 3.5 years $\rightarrow$ `MEETS_REQUIREMENT` (satisfies 3.0 year baseline).
  - Candidate with 1.5 years $\rightarrow$ `BELOW_REQUIREMENT` (deficit of 1.5 years).

---

## 4. UI Metric Cards

In `search.html` and `search.css`:
- `#srch-sm-exp-status` renders the aggregate experience comparison verdict.
- `#srch-sm-prof-status` renders the aggregate proficiency alignment status.
- Text is styled with semantic classes (`srch-sm-text-success` or `srch-sm-text-danger`).
