# Module 34 — Search Frontend Architecture

## 1. Overview
Module 34 delivers a high-performance, accessible, responsive frontend search application that serves as the visual and interaction layer of the Hirr Unified Search Platform (HUSP). The architecture adheres strictly to vanilla web standards (HTML5, CSS3, ES modules) without external UI frameworks.

---

## 2. Component Hierarchy & Layout Structure

```
+------------------------------------------------------------------------+
| User Topbar (#user-topbar)                                             |
| [Brand Logo] [Search Input (⌘K)] [Navigation Tabs] [User Profile]       |
+------------------------------------------------------------------------+
| Search Hero Container (.srch-hero-card)                               |
|   +------------------------------------------------------------------+ |
|   | Search Input Bar (#srch-input-bar)                               | |
|   | [Icon] [Text Input (role="combobox")] [⌘K] [Clear ✕] [Search Btn]| |
|   |   +------------------------------------------------------------+ | |
|   |   | Autocomplete Dropdown (#srch-autocomplete-dropdown)        | | |
|   |   | (Module 32 entity matches + Module 33 query suggestions)   | | |
|   |   +------------------------------------------------------------+ | |
|   +------------------------------------------------------------------+ |
|   | Summary & Recent Chips: "Showing results for..." [Recent Chips ✕] |
|   | Category Tabs: [All] [Candidates] [Jobs] [Companies] [Documents]  |
+------------------------------------------------------------------------+
| Content Grid (.srch-content-grid)                                      |
| +--------------------+ +-------------------------+ +-----------------+ |
| | Left Sidebar       | | Center Results Column   | | Right Sidebar   | |
| | (.srch-col-left)   | | (.srch-col-center)      | | (.srch-col-right| |
| | - Location filter  | | - Partial Banner        | | - Trending terms| |
| | - Work Mode pills  | | - Loading Skeleton      | | - Search tips   | |
| | - Company filter   | | - Error State + Retry   | | - Footer links  | |
| | - Experience filter| | - Empty State Card      | +-----------------+ |
| | - Dynamic Facets   | | - Results Toolbar (Sort)|                     |
| | - Apply & Reset    | | - People/Candidate Sec  |                     |
| +--------------------+ | - Jobs Section          |                     |
|                        | - Companies Section     |                     |
|                        | - Documents Section     |                     |
|                        | - Suggestions Pills     |                     |
|                        | - Pagination Row        |                     |
|                        +-------------------------+                     |
+------------------------------------------------------------------------+
| Global Footer (#user-footer)                                           |
+------------------------------------------------------------------------+
```

---

## 3. Module Breakdown & Responsibilities

### 3.1 `search.api.js` (API Boundary)
- Encapsulates network operations using `apiClient` (`HttpClient`).
- Handles URL serialization, parameter sanitization, and request sequencing.
- Exposes typed methods for `search()`, `getAutocomplete()`, `getQuerySuggestions()`, `getPopularSearches()`, `getRecentSearches()`, `saveRecentSearch()`, `deleteRecentSearch()`, `clearRecentSearches()`, and `getFacets()`.

### 3.2 `search.js` (Controller & Interaction Engine)
- **State Coordination**: Maintains `currentParams` (`q`, `type`, `page`, `size`, `sort`, `location`, `workMode`, `company`, `experience`).
- **History & URL Synchronization**: Updates browser URL via `history.pushState` on every user search action.
- **Race Condition Prevention**: Employs `AbortController` cancellation for in-flight autocomplete and search queries.
- **Accessible Combobox Management**: Manages keyboard interactions (`ArrowDown`, `ArrowUp`, `Enter`, `Escape`) and ARIA roles.
- **Safe DOM Rendering**: Escapes all untrusted server text using `escapeHtml()`.

### 3.3 `search.html` (Semantic Markup)
- Semantic HTML structure (`<header role="search">`, `<main>`, `<aside>`, `<nav>`).
- Full ARIA markup: `role="combobox"`, `aria-autocomplete="list"`, `aria-expanded="false"`, `role="listbox"`, `role="option"`.
- Layout skeletons, error alert cards, empty result placeholders, and tablist containers.

### 3.4 `search.css` (Visual System & Responsiveness)
- Bounded card layouts, subtle box-shadows, and typography tokens.
- Shimmer animation keyframes for loading skeletons.
- Responsive breakpoints for mobile (<768px), tablet (768px-1024px), and desktop (>1024px).
- Reduced-motion accessibility compliance.

