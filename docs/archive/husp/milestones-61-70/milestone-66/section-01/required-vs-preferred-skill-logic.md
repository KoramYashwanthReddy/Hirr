# Module 66: Required vs Preferred Skill Logic

## 1. Disaggregation Principles

In recruitment workflows, evaluating all skills into a single flat bucket distorts the candidate's true fit. A candidate who matches 10 "nice-to-have" skills but lacks the single "must-have" core language should never be scored above a candidate who possesses the core requirement.

Module 66 enforces a strict architectural disaggregation between:
1. **Required Skills (`REQUIRED`)**: Mandatory qualifications without which the candidate cannot perform the role.
2. **Preferred Skills (`PREFERRED`)**: Bonus qualifications, secondary tools, or nice-to-have capabilities.

---

## 2. Quantitative Metric Separation

The engine calculates two independent coverage percentages:

### 2.1. Required Skill Coverage ($C_{req}$)
$$C_{req} = \begin{cases} 
100.0\%, & \text{if } N_{req} = 0 \\
\left(\frac{M_{req}}{N_{req}}\right) \times 100, & \text{if } N_{req} > 0 
\end{cases}$$
Where:
- $N_{req}$ = Total count of required skills for the job.
- $M_{req}$ = Count of required skills matched by the candidate.

### 2.2. Preferred Skill Coverage ($C_{pref}$)
$$C_{pref} = \begin{cases} 
100.0\%, & \text{if } N_{pref} = 0 \\
\left(\frac{M_{pref}}{N_{pref}}\right) \times 100, & \text{if } N_{pref} > 0 
\end{cases}$$
Where:
- $N_{pref}$ = Total count of preferred skills for the job.
- $M_{pref}$ = Count of preferred skills matched by the candidate.

---

## 3. Safe Edge-Case Handling

| Scenario | $N_{req}$ | $N_{pref}$ | Required Coverage | Preferred Coverage | Composite Score | Handling Rationale |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| **Standard Role** | 4 | 2 | $75.0\%$ (3/4) | $50.0\%$ (1/2) | $67.5\%$ | Standard weighted blend |
| **No Preferred Skills** | 3 | 0 | $100.0\%$ (3/3) | $100.0\%$ (safe) | $100.0\%$ | Role has no bonus requirements; candidate matches all mandatory |
| **No Required Skills** | 0 | 4 | $100.0\%$ (safe) | $50.0\%$ (2/4) | $85.0\%$ | Open-ended role with only preferences |
| **Zero Total Skills** | 0 | 0 | $100.0\%$ (safe) | $100.0\%$ (safe) | $100.0\%$ | Empty requisition baseline |

---

## 4. UI Presentation Disaggregation

In the frontend modal (`#srch-skill-match-modal`):
- Required and Preferred skills are rendered in separate gauge cards (`#srch-sm-req-card` and `#srch-sm-pref-card`).
- Tags are color-coded independently:
  - Required matches: High-contrast Green (`#16A34A`)
  - Required gaps: High-contrast Red (`#DC2626`)
  - Preferred matches: Purple (`#7C3AED`)
  - Preferred gaps: Slate Gray (`#64748B`)
