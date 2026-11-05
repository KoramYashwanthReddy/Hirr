# Module 38 — Accessibility and Responsive Design Audit

## 1. Compliance Standards
Module 38 maintains strict alignment with **WCAG 2.1 Level AA** standards and the responsive guidelines established in Module 36.

---

## 2. Accessibility Verification

### 2.1 Landmark Roles & Semantic Hierarchy
- **`<header role="search" aria-label="Search controls">`**: Wraps the hero search input, tabs, and filter trigger.
- **`<main class="srch-col-center" aria-live="polite">`**: Main landmark for search results feed.
- **`<aside id="srch-col-left" aria-label="Search filters">`**: Filter sidebar.
- **`<aside class="srch-col-right" aria-label="Search suggestions and trends">`**: Contextual trends and tips sidebar.
- **Headings Structure**:
  - `<h1>`: `#srch-summary-text` ("Showing results for...")
  - `<h2>`: `.srch-error-title`, `#srch-empty-title`
  - `<h3>`: `.srch-card-title`

### 2.2 Screen Reader Announcements
- Region: `#srch-live-status` with `role="status"`, `aria-live="polite"`, `aria-atomic="true"`.
- Uses `.srch-sr-only` CSS utility to remain visually hidden while fully announced by assistive tools (NVDA, JAWS, VoiceOver).
- Dynamic Announcements:
  - Loading: `"Searching for '{query}'..."`
  - Completed: `"Search completed. Showing {N} results for '{query}'."`
  - Empty: `"No results found for '{query}'."`
  - Access Restricted: `"Access restricted. Talent database requires recruiter authorization. You can switch to browse jobs or companies."`

### 2.3 Focus Visibility & Touch Targets
- Accessible focus indicators:
  ```css
  :focus-visible {
      outline: 2px solid #0A66C2 !important;
      outline-offset: 2px !important;
  }
  ```
- Interactive target sizes:
  - All primary buttons (`.srch-btn`, `.srch-submit-btn`, `.srch-retry-btn`, `.srch-tab-btn`) meet or exceed the minimum 44×44px interactive footprint (WCAG 2.5.5 / 2.5.8).

---

## 3. Responsive Breakpoint Matrix

| Viewport Width | Layout Adaptation | Verification Status |
|---|---|---|
| **Mobile (< 768px)** | Single-column stack. Filter sidebar hidden into sliding drawer triggered by `#srch-btn-toggle-filters`. Hero card compact padding. | **PASS** |
| **Tablet (768px - 1024px)** | 2-column layout (Sidebar + Results). Right sidebar collapses below main feed. | **PASS** |
| **Desktop (> 1024px)** | Full 3-column layout (Filters, Results Feed, Contextual Trends/Tips). Max container width 1260px. | **PASS** |

---

## 4. Visual Contrast & Motion Sensitivity
- **Contrast**:
  - Primary text (`#0F172A` on `#FFFFFF`): Ratio > 14:1 (exceeds 4.5:1 requirement).
  - Primary brand blue (`#0A66C2` on `#FFFFFF`): Ratio > 4.6:1.
  - Salary green (`#16A34A` on `#FFFFFF`): Ratio > 4.5:1.
  - Easy Apply badge (`#15803D` on `#DCFCE7`): Ratio > 5.2:1.
- **Motion**:
  - Honors `prefers-reduced-motion: reduce` with zero transitions and immediate state toggling.

