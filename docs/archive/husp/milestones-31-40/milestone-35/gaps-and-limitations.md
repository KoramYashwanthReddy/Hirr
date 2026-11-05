# Module 35 — Gaps, Limitations, and Future Considerations

## 1. Scope Boundaries and Reserved Modules
In accordance with the canonical 60-module roadmap, Module 35 delivers the core search state, history, and interaction management layer. Subsequent capabilities are strictly reserved for later roadmap phases:

1. **Comprehensive Accessibility & Responsive Quality Remediation (Module 36)**:
   - Deep screen-reader voice evaluation (JAWS, NVDA, VoiceOver), high-contrast accessibility themes, and automated WCAG 2.1 AA audits are assigned to **Module 36: Search Accessibility, Responsive Design, and Interaction Quality**.
2. **Role-Specific Search Experiences & Workspaces (Modules 37–42)**:
   - Role-governed search workspaces (e.g., recruiter candidate search, company administrator employee auditing, hiring manager candidate reviews) belong to Modules 37–42.
3. **General Search Caching Platform (Module 43)**:
   - Client-side or distributed Redis cache layers for query result caching across sessions are assigned to Module 43.
4. **Platform-Wide Data Governance & Search Privacy Auditing (Module 44)**:
   - Comprehensive data retention enforcement, GDPR compliance auditing, and sensitive information redaction at the platform level belong to Module 44.

---

## 2. Technical Limitations & Browser Notes
- **Direct Link Sharing**: When a user shares a search URL containing specific filter constraints, the recipient's browser reconstructs the exact state via `fromSearchParams()` and executes search. If the recipient lacks authorization to view certain restricted results, the backend enforces server-side access control.
- **Back/Forward Cache (bfcache)**: In browsers with aggressive bfcache policies, `popstate` rehydrates the state snapshot cleanly. If the user was logged out in another tab, the auth guard in `search.html` immediately intercepts navigation and routes to `/auth/login/`.

