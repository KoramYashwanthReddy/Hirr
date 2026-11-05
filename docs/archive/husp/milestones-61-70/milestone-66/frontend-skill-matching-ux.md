# Module 66: Frontend Skill Matching UX and Interaction Design

## 1. Design System & LinkedIn Alignment

The Module 66 frontend user interface follows the clean, professional aesthetic of HirrApp and LinkedIn's talent search workflow:
- **Card-Based Visual Hierarchy**: Distinct cards for candidate header, score gauge, metric cards, skill tag breakdown, and evidence rows.
- **Color Semantics**:
  - Primary Brand Blue (`#0A66C2`) for interactive actions and canonical links.
  - Success Green (`#16A34A` / `#DCFCE7`) for satisfied requirements and high fit.
  - Gap Red (`#DC2626` / `#FEE2E2`) for missing mandatory skills.
  - Preferred Purple (`#7C3AED` / `#EDE9FE`) for preferred / bonus skills.
  - Neutral Gray (`#F8FAFC` / `#E2E8F0`) for borders and surfaces.

---

## 2. Component Breakdown

### 2.1. Candidate Card Trigger Button
On candidate cards in the people search results:
- A prominent button `🎯 Skill Match` is mounted on each candidate profile card.
- Clicking the button extracts `data-candidate-id`, `data-candidate-name`, and `data-candidate-skills` and triggers `openSkillMatchModal()`.

### 2.2. Modal Dialog (`#srch-skill-match-modal`)
- **Header**:
  - Modal Title: "Candidate Skill Match Analysis"
  - Engine Badge: "Deterministic Engine"
  - Close button (`#srch-sm-close`)
- **Target Header Banner**:
  - Candidate Name & Title on left
  - "VS" circular divider
  - Target Job Requisition on right
- **Composite Score Highlight Box**:
  - Prominent score gauge (`#srch-sm-composite-score`)
  - Status verdict (`#srch-sm-match-verdict`)
  - Legal disclaimer explaining 70/30 deterministic calculation
- **Metrics Grid**:
  - Required Skills Card (Match count + percentage + progress bar)
  - Preferred Skills Card (Match count + percentage + progress bar)
  - Experience Comparison Card (Status pill)
  - Proficiency Alignment Card (Status pill)
- **Breakdown Section**:
  - Matched Required pills
  - Missing Required pills
  - Matched Preferred pills
  - Missing Preferred pills
- **Traceable Evidence List**:
  - Detailed audit table with natural language explanation per requirement.

---

## 3. Accessibility & WAI-ARIA Support

- **Dialog Role**: `role="dialog"` and `aria-modal="true"`.
- **Labeling**: `aria-labelledby="srch-sm-modal-title"`.
- **Keyboard Navigation**: Esc key closes modal; Tab navigates through close button and interactive elements.
- **Screen Reader Announcements**: Uses `announceStatus()` to notify assistive technologies when match scores load.
