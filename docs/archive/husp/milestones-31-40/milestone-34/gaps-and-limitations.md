# Module 34 — Gaps, Limitations, and Future Considerations

## 1. Scope Boundaries and Reserved Capabilities
In accordance with the HUSP canonical 60-module roadmap, Module 34 delivers the core search frontend, result pages, and navigation. The following areas are strictly reserved for subsequent modules:

1. **Comprehensive Search State & Interaction Management (Module 35)**:
   - Deep search state preservation (session storage cache, back/forward cache rehydration, complex scroll position recovery, active facet selection across multi-tab sessions) is assigned to **Module 35: Search State, History, and Interaction Management**.
2. **Search Accessibility & Responsive Quality Remediation Pass (Module 36)**:
   - Automated screen-reader auditing across NVDA/VoiceOver, high-contrast theme overrides, and deep WCAG compliance verification belong to **Module 36: Search Accessibility, Responsive Design, and Interaction Quality Remediation**.
3. **Role-Specific Search Experiences (Modules 37–42)**:
   - Specialized recruiter candidate pipeline search, company admin talent analytics views, hiring manager interview candidate search, and governance auditing portals belong to Modules 37–42.
4. **AI-Powered Semantic Search & Conversational Explanations**:
   - Explicitly prohibited in Module 34. HUSP maintains deterministic lexical and structured retrieval at this stage.

---

## 2. Technical Limitations & Environment Considerations
- **Mock Fallback Handling**: In test environments or when the backend OpenSearch service is temporarily offline, the frontend safely renders a clean empty or error state with a retry option rather than fabricating fictitious candidate or job data.
- **Dynamic Facets Rendering**: While `GET /api/v1/search/facets` is supported via `searchApi.getFacets()`, complex multi-select hierarchical facet trees are rendered progressively as backend facet schemas expand in later indexing phases.

