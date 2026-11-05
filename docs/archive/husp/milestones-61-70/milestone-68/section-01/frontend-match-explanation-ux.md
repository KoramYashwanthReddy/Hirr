# Module 68: Candidate Match Explanation — Frontend UX & Accessibility

## 1. User Interface Overview

The frontend user experience for Candidate Match Explanation is integrated seamlessly into the unified search workspace (`search.html`, `search.css`, `search.js`, `search.api.js`).

Recruiters and hiring managers inspecting candidate search results can click the `📊 Match` button on any candidate card to open an interactive, accessible modal dialog displaying the comprehensive evaluation breakdown.

---

## 2. Modal Layout & Visual Hierarchy

The modal dialog (`#srch-match-modal`) is structured into clear visual sections:

```
+----------------------------------------------------------------------------------+
| Candidate Match Explanation & Evidence Scoring                           [X]    |
+----------------------------------------------------------------------------------+
|                                                                                  |
|  +--------------------+  Candidate: Sarah Connor                                 |
|  |       95.3%        |  Requisition: Senior Backend Engineer (REQ-104)         |
|  |  EXCELLENT_MATCH   |  Eligibility: [ ELIGIBLE ]                               |
|  +--------------------+  Tally: 11/12 Required Met | 0/0 Preferred               |
|                                                                                  |
|  +----------------------------------------------------------------------------+  |
|  | Dimensional Breakdown                                                      |  |
|  | Required Skills       [=========================>   ] 90.0%  (Weight: 46.7%)  |  |
|  | Preferred Skills      [Not Applicable - Weight Redistributed]                 |  |
|  | Relevant Experience   [============================>] 100.0% (Weight: 33.3%)  |  |
|  | Education             [============================>] 100.0% (Weight: 20.0%)  |  |
|  | Certifications        [Not Applicable - Weight Redistributed]                 |  |
|  +----------------------------------------------------------------------------+  |
|                                                                                  |
|  +----------------------------------------------------------------------------+  |
|  | Evidence Breakdown                                                         |  |
|  | [ (11) Matched Requirements ]  [ (1) Partial ]  [ (0) Missing ]            |  |
|  | --------------------------------------------------------------------------  |  |
|  |  * [REQUIRED_SKILL] Java: EXPERT (Req: ADVANCED) +10.0 pts                  |  |
|  |  * [REQUIRED_SKILL] Spring Boot: ADVANCED (Req: ADVANCED) +10.0 pts         |  |
|  |  * [EDUCATION] B.S. Computer Science (Req: Bachelors) +20.0 pts            |  |
|  +----------------------------------------------------------------------------+  |
|                                                                                  |
|  Formula: Score = (ReqSkills: 90.0 * 0.467) + (RelExp: 100.0 * 0.333) + ...     |
|                                                                                  |
|  [i] Algorithmic Transparency Disclaimer: This evaluation was generated ...      |
+----------------------------------------------------------------------------------+
```

---

## 3. UI Component Details

### 3.1 Score Hero & Status Badges
- **Score Circle (`.srch-match-score-circle`)**: 80px circular badge with a bold score percentage. Color-coded dynamically based on the score tier (Green for $\ge 90\%$, Blue for $\ge 75\%$, Amber for $\ge 60\%$, Orange for $\ge 40\%$, Red for $< 40\%$).
- **Tier Badge (`.srch-match-tier-badge`)**: Displays text label (e.g., `EXCELLENT MATCH`).
- **Eligibility Verdict**: Visual pill indicating whether the candidate passed mandatory thresholds. If `INELIGIBLE`, an alert box displays all `unmetMandatoryReasons`.

### 3.2 Five-Bar Dimensional Grid
Each dimension is rendered with:
- Dimension label and weight percentage badge.
- Horizontal bar (`.srch-match-progress-fill`) filled to the dimension's raw percentage score.
- Plain-English status explanation (e.g. `Matched 4 of 4 required skills`).
- When a dimension is not required on the job requisition, the bar is styled in muted gray with an explanatory label: `Not configured on job — weight redistributed`.

### 3.3 Tabbed Evidence Inspector
Allows recruiters to drill down into specific requirements:
- **Tab 1: Matched Requirements (`✅`)**: Shows all requirements fully satisfied, along with points awarded and verification status.
- **Tab 2: Partially Matched / Unverified (`⚠️`)**: Highlights areas where candidate has partial proficiency or where an uploaded credential requires HR verification.
- **Tab 3: Missing Requirements (`❌`)**: Explicit list of unmet mandatory or preferred criteria.

### 3.4 Mathematical Formula Display
Renders the exact linear equation evaluated for the candidate in a monospace code block, providing full transparency to recruiters.

### 3.5 Transparency Disclaimer
A persistent callout at the bottom of the modal:
> "This evaluation was generated deterministically by HUSP Module 68 against configured requisition requirements. This is an informational assessment and does not constitute an automated employment decision."

---

## 4. Accessibility & WAI-ARIA Conformance

1. **Modal Attributes**:
   - `role="dialog"`
   - `aria-modal="true"`
   - `aria-labelledby="srch-match-modal-title"`
2. **Keyboard Navigation**:
   - `Escape` key closes the dialog cleanly and restores focus to the triggering `📊 Match` button.
   - Tab navigation is trapped within the active dialog.
3. **Screen Reader Optimization**:
   - Evidence tabs use `role="tab"`, `aria-selected="true/false"`, and `aria-controls`.
   - Score percentages include clear `aria-label` text describing both the percentage and the tier.

