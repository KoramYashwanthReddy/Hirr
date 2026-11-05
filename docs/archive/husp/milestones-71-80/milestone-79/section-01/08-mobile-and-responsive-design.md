# HUSP Module 79 — Document 08
## Mobile and Responsive Design

### 1. Viewport Adaptation Strategy

Recruiters and hiring managers access HUSP from diverse hardware environments, ranging from multi-monitor 4K desktop workstations to mobile tablets and smartphones. Module 79 implements a fully responsive layout without degrading desktop productivity:

- **Desktop (>= 1200px)**:
  - Three-column grid: Left sidebar filters (280px), Center results feed (flexible), Right sidebar tips & trending widgets (300px).
  - All filters and active chips visible simultaneously.
- **Laptop / Tablet Landscape (992px – 1199px)**:
  - Two-column grid: Left sidebar filters and Center results feed. Right widgets collapse below or hide.
- **Mobile & Tablet Portrait (< 992px)**:
  - Single-column flow: Left sidebar collapses into an accessible slide-over drawer (`#srch-col-left.open.mobile-open`).
  - `#srch-btn-toggle-filters` displays a dynamic active filter count badge (`#srch-filter-count-badge`).
  - Opening the drawer triggers `#srch-drawer-backdrop` with backdrop blur, trapping focus inside the drawer until closed.
  - Pressing `Escape` or tapping the backdrop immediately dismisses the drawer and restores focus to the toggle button.

---

### 2. Touch Target and Form Usability

Following mobile accessibility guidelines:
- All interactive controls (buttons, filter checkboxes, mode tabs, dismiss chips) provide a minimum hit target of 44x44 CSS pixels on mobile viewports.
- Spacing between filter rows prevents accidental tap collisions.
- Search input bar uses `autocomplete="off"` and `autocorrect="off"` to prevent mobile OS virtual keyboard auto-replacements on technical keywords.
- Zero horizontal overflow (`overflow-x: hidden` on viewport roots) prevents horizontal panning glitches.

