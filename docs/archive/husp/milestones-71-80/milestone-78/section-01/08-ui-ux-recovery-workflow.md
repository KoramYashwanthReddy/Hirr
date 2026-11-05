# HUSP Module 78 — UI/UX Recovery Workflow

## Frontend Presentation, Banners, Cards, Diff Modal, and Revert Bar

### 1. Zero-Result State Presentation

When a search returns zero results, the standard empty state (`#srch-empty-state`) is augmented with the recovery banner (`#srch-empty-recovery-container`):

```
+---------------------------------------------------------------------------------+
| 🔍 No Direct Results Found  [ ZERO_RESULTS ]                                    |
| No results matched your search criteria. Review suggested keyword, skill, and    |
| location alternatives:                                                          |
|                                                                                 |
| +--------------------------------+ +------------------------------------------+ |
| | [SKILL_RELAXATION]         #2 | | [LOCATION_EXPANSION]                  #3 | |
| | Relax Skill Conjunctions       | | Expand to Regional (Telangana, India)    | |
| | Original: Java AND Spring...   | | Original: location: Hyderabad            | |
| | Proposed: Java AND (Spring...) | | Proposed: location: Telangana, India     | |
| | [ Apply & Search ]  [Preview]  | | [ Apply & Search ]  [Preview]            | |
| +--------------------------------+ +------------------------------------------+ |
+---------------------------------------------------------------------------------+
```

---

### 2. Low-Result State Presentation

When a search yields fewer than 3 results, the results are displayed normally in `#srch-results-container`, with a subtle amber banner rendered immediately above the result cards:
```
+---------------------------------------------------------------------------------+
| ⚡ Low Yield (2 Matches)  [ LOW_RESULTS ]                                        |
| Search returned fewer results than typical. Explore optional broadenings:      |
+---------------------------------------------------------------------------------+
```

---

### 3. Alternative Query Preview Modal

Clicking **"Preview"** on any card opens the accessible `#srch-recovery-preview-modal`:
- Displays diff lines:
  - `MODIFIED` (Amber): Condition changed
  - `ADDED` (Green): New condition introduced
  - `REMOVED` (Red): Condition removed
  - `UNCHANGED` (Slate): Baseline criterion preserved
- Shows detailed reasoning and impact assessment.
- Provides **"Discard"** and **"Apply & Search"** actions.

---

### 4. Floating Revert Bar

When a recruiter clicks "Apply & Search", the system records the action and immediately presents `#srch-revert-original-query-bar`:
```
⚡ Showing recovered search for "Java OR Kubernetes". Original: "Java AND Kubernetes"   [↩ Return to Original Query]
```
Clicking **"Return to Original Query"** restores the recruiter's exact previous query and re-executes search instantly.

