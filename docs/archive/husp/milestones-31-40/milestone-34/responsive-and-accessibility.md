# Module 34 — Responsive Design and Accessibility

## 1. Overview
The Module 34 search experience is engineered for full device responsiveness and semantic accessibility across desktop, laptop, tablet, and mobile viewports.

---

## 2. Responsive Breakpoint Design

### 2.1 Viewport Breakpoints
- **Desktop (>1024px)**:
  - 3-column layout: Left Filters Sidebar (260px) + Center Results Feed (flexible) + Right Sidebar (300px).
  - Search input with full horizontal expansion and inline shortcuts.
- **Tablet (768px - 1024px)**:
  - 2-column layout: Left Filters Sidebar (240px) + Center Results Feed (flexible).
  - Right sidebar hidden (`display: none !important`) to maximize readability of result cards.
- **Mobile (<768px)**:
  - 1-column single-feed layout.
  - Left filter sidebar collapsed into toggleable drawer.
  - Category tabs bar enables horizontal scroll with touch momentum (`-webkit-overflow-scrolling: touch; scrollbar-width: none`).
  - Search input bar stacks padding and maintains 44px minimum touch targets.

---

## 3. Accessibility (a11y) Implementation

### 3.1 ARIA Semantics & Roles
- **Search Region**: `<header class="srch-hero-card" role="search" aria-label="Search controls">`
- **Combobox Input**:
  - `role="combobox"`
  - `aria-autocomplete="list"`
  - `aria-expanded="false"` (toggled dynamically to `true` when dropdown opens)
  - `aria-controls="srch-autocomplete-dropdown"`
  - `aria-label="Search query"`
- **Suggestions Dropdown**:
  - `role="listbox"`
  - `id="srch-autocomplete-dropdown"`
  - `aria-label="Search suggestions"`
- **Suggestion Items**:
  - `role="option"`
  - Dynamically highlights active item with visual border and `aria-selected` behavior.
- **Live Regions**:
  - Results main container marked with `aria-live="polite"` so screen readers announce count changes without interrupting active focus.
  - Errors and partial results marked with `role="alert"`.

### 3.2 Keyboard Navigation
- **Global Shortcut**: `⌘K` (macOS) or `Ctrl+K` (Windows/Linux) focuses the search input from anywhere on the page.
- **Arrow Keys**: `ArrowDown` and `ArrowUp` cycle through autocomplete suggestions.
- **Enter Key**: Selects active suggestion or executes unified search.
- **Escape Key**: Closes suggestion dropdown immediately.
- **Tab Key**: Preserves natural focus order through interactive buttons and links.

### 3.3 Visual Contrast & Motion
- Meets WCAG 2.1 AA text contrast standards across dark slate text (`#0F172A`) on white/light gray backgrounds (`#FFFFFF` / `#F8FAFC`).
- High-contrast primary action buttons (`#0A66C2` with white text).
- Respects `prefers-reduced-motion`: disables loading skeleton shimmer animation and smooth layout transitions for sensitive users.

