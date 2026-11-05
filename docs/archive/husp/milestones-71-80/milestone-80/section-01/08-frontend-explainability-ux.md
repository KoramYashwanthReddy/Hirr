# HUSP Module 80: Frontend Explainability UX and Accessibility

## 1. Overview

The Module 80 frontend UX integrates seamlessly into `search.html`, `search.css`, and `search.js` without third-party frameworks. It provides recruiters and hiring managers with one-click access to ranking transparency directly from candidate and job search result cards.

---

## 2. Component Design

### 2.1 The "Why this rank?" Action Trigger
- **Positioning**: Rendered alongside Match, Eligibility, and Shortlist action buttons on candidate result cards and job requisition cards.
- **Visual Style**: Distinctive indigo pill button (`.srch-ranking-explain-btn`) with scale icon (`⚖️ Why this rank?`).
- **Telemetry Attributes**: Passes `data-candidate-id`, `data-rank`, `data-score`, `data-match-score`, and `data-domain` directly to the modal opener.

### 2.2 The Explainability Modal Dialog (`#srch-ranking-explain-modal`)
- **Header**: Icon, title ("Search Ranking & Decision Transparency"), and dynamic subtitle reflecting candidate name and rank number.
- **Summary Banner**: Displays four primary metrics:
  1. Result Identity (Candidate name, verified badge, domain pill)
  2. Ranking Position (`#1 of 24 results`)
  3. Search Relevance Score (`0.99 / 1.00`)
  4. Recruitment Match Score (`🎯 88%` with distinction footnote)
  5. Eligibility Status Pill (`✓ Fully Eligible` vs `⚠ Below Requirement`)
- **Matching Criteria Section**: Green checkmark pills for satisfied skills, red cross pills for missing criteria, and star badges for preferred skills.
- **Factor Contributions Table**: Categorized breakdown with directional badges (`▲ +0.14`, `● Baseline`, `■ 0.00`) and monospace evidence citations.
- **Personalization Transparency Card**: Explains whether personalized boosts were applied, the exact boost points, and recruiter preferences that matched.
- **Decision Trace Steps**: Step-by-step audit log with running scores.
- **Audit & Governance Notice**: Scoring model version, audit ID, timestamp, and transparency guarantee.

---

## 3. Accessibility (a11y) & Responsiveness
- **ARIA Standards**:
  - `role="dialog"`
  - `aria-modal="true"`
  - `aria-labelledby="srch-explain-modal-title"`
  - High-contrast text compliance (WCAG 2.1 AA)
- **Keyboard Navigation**:
  - `Escape` key closes the modal immediately.
  - Close button and Done button are tab-navigable with visible focus outlines.
- **Responsive Layout**:
  - Mobile cards stack stat boxes vertically on screens under `768px`.
  - Tables scroll horizontally in `.srch-explain-table-wrap` without breaking container width.

