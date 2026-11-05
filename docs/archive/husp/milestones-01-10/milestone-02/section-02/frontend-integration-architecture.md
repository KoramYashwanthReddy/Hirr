# Hirr Unified Search Platform (HUSP) — Module 02: Frontend Integration Architecture

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_FRONTEND_INTEGRATION_ARCHITECTURE.md`

---

## 2. Frontend Architectural Baseline & Constraints

The HirrApp frontend strictly employs a modern, lightweight, standards-compliant baseline:

* **Markup**: Semantic HTML5.
* **Styling**: Standard CSS3 using CSS Custom Properties (Design Tokens), Flexbox, and CSS Grid.
* **Scripting**: Pure **Vanilla JavaScript** (ES6+ modules and classic scripts).
* **Strict Framework Ban**: The introduction of React, Vue, Angular, Svelte, Next.js, or Nuxt.js is strictly prohibited. All HUSP search capabilities must integrate natively into the existing Vanilla JS codebase.
* **Security Separation**: The frontend presentation layer is explicitly classified as untrusted. Authorization, tenant isolation, and candidate PII masking are enforced strictly at the backend layer.

---

## 3. Modular Frontend Architecture Organization

To eliminate duplicate search scripts while adhering to HirrApp conventions, all shared HUSP frontend capabilities reside in a centralized common search module:

```
frontend/app/common/search/
├── husp-search-client.js          # Unified HTTP REST API client (Fetch + AbortController)
├── husp-autocomplete.js           # WAI-ARIA compliant typeahead & combobox controller
├── husp-facet-drawer.js           # Reusable multi-domain facet filtering component
├── husp-search-modal.html         # Global overlay modal template for quick discovery
├── husp-search-modal.js           # Modal lifecycle, keyboard shortcuts, history drawer
└── husp-search.css                # Standardized styling leveraging HirrApp design tokens
```

---

## 4. Integration Points Across Existing Pages

```
+-----------------------------------------------------------------------------------+
|                           EXISTING FRONTEND PAGES & WORKFLOWS                      |
+-----------------------------------------------------------------------------------+
|  1. GLOBAL TOPBAR                | Bound to #usr-global-search with Ctrl+K / Cmd+K|
|  (app/user/layout/topbar/)       | Uses husp-autocomplete.js for instant typeahead|
+----------------------------------+------------------------------------------------+
|  2. UNIVERSAL SEARCH PAGE        | Full multi-category search interface           |
|  (app/user/search/search.html)   | Uses husp-search-client.js and facet drawer    |
+----------------------------------+------------------------------------------------+
|  3. JOB DISCOVERY CATALOG        | Dedicated candidate job search                 |
|  (app/user/jobs/jobs.html)       | Uses husp-facet-drawer.js with salary sliders  |
+----------------------------------+------------------------------------------------+
|  4. RECRUITER TALENT SOURCING    | Sourced candidate pipeline search              |
|  (app/recruiter/, app/user/net/) | Displays PII-masked talent cards               |
+-----------------------------------------------------------------------------------+
```

---

## 5. Client Request Lifecycle & State Management

```mermaid
sequenceDiagram
    autonumber
    actor User as User Typing
    participant Input as Search Input Element
    participant Auto as husp-autocomplete.js
    participant Client as husp-search-client.js
    participant API as Gateway REST API (/api/v1/search)
    
    User->>Input: Types "softw"
    Input->>Auto: onInput event
    Note over Auto: 1. Cancel active AbortController<br/>2. Debounce input (300ms)
    
    Auto->>Client: getSuggestions("softw")
    Client->>API: GET /api/v1/search/suggestions?prefix=softw (with Bearer JWT)
    API-->>Client: 200 OK (JSON Suggestions)
    Client-->>Auto: Parsed Suggestion DTOs
    
    Note over Auto: Render ARIA Combobox Dropdown:<br/>- Set aria-expanded="true"<br/>- Highlight matching prefix<br/>- Enable Up/Down keyboard navigation
    Auto-->>User: Visual Suggestion Dropdown
    
    User->>Input: Presses Enter or Clicks Suggestion
    Note over Auto: 1. Update window.history.pushState<br/>2. Navigate to /app/user/search/search.html?q=Software
    Auto->>Client: executeSearch({q: "Software", page: 0})
    Note over Client: Display Skeleton Loading Cards
    Client->>API: GET /api/v1/search?q=Software
    API-->>Client: 200 OK (Results & Facets)
    Note over Client: Render Result Cards & Update Facet Drawer
```

---

## 6. Accessibility (WCAG 2.1 AA) & Keyboard Conventions

To achieve compliance with accessibility regulations, all HUSP search components strictly implement the W3C WAI-ARIA Combobox design pattern:

### 6.1 Required HTML & ARIA Attributes
```html
<div class="usr-search-container" role="combobox" aria-expanded="false" aria-haspopup="listbox" aria-owns="usr-search-results-list">
    <input type="search" 
           id="usr-global-search" 
           class="usr-search-input"
           autocomplete="off"
           aria-autocomplete="list"
           aria-controls="usr-search-results-list"
           aria-activedescendant=""
           placeholder="Search jobs, skills, companies... (Press ?K)">
    
    <div id="usr-search-live-region" class="sr-only" aria-live="polite" aria-atomic="true"></div>
    
    <ul id="usr-search-results-list" role="listbox" class="usr-search-dropdown" hidden>
        <!-- Injected options with role="option" and unique IDs -->
    </ul>
</div>
```

### 6.2 Keyboard Navigation Protocol
* `Ctrl+K` / `Cmd+K`: Globally focuses search input from anywhere in the application.
* `ArrowDown`: Moves active selection to the next suggestion, updating `aria-activedescendant` and highlighting the list item visually.
* `ArrowUp`: Moves active selection to the previous suggestion.
* `Enter`: Dispatches search with the active highlighted suggestion or entered query string.
* `Escape`: Closes the autocomplete dropdown and restores focus to the input.

---

## 7. Resilient UI States & Error Handling

* **Loading Skeleton State**: Displays animated CSS skeleton cards while queries are in-flight, preventing layout shifts (CLS < 0.1).
* **Empty / Zero-Result State**: When `totalHits == 0`, renders a clean empty state graphic with helpful query alternatives: *"No jobs matched your exact filters. Try broadening your location or checking skill synonyms."*
* **Degraded / Outage State**: If the backend search cluster is experiencing transient issues, the UI renders search results seamlessly from the local fallback engine, displaying a subtle notice: *"Search is currently operating in low-latency fallback mode."*
* **Network Error State**: If connection fails entirely, displays a dismissible toast alert without clearing the user's active filter selections.

