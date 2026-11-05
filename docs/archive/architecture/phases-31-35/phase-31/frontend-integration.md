# Module 31 — Frontend Integration

## 1. Overview and Architectural Standard

In strict compliance with HirrApp's architectural standards, all frontend integration is implemented in **semantic HTML5, modern CSS3, and Vanilla JavaScript (ES6+)**. No third-party frontend frameworks (React, Angular, Vue, Svelte) are used.

The candidate recommendations component is located at:
`frontend/app/user/dashboard/candidate-recommendations.js`

---

## 2. Component Design & Capabilities

The component provides a self-contained widget embedded within the Candidate User Dashboard (`/app/user/dashboard`):

```
+-----------------------------------------------------------------------------------------+
| Next-Best Actions & Career Insights                                    [ Refresh ]      |
| Deterministic, explainable guidance to advance your job search                          |
+-----------------------------------------------------------------------------------------+
| PRIORITIZED NEXT ACTIONS                                                                |
| [ URGENT ] Respond to Formal Offer                                      [ Take Action ] |
|            Review compensation package (USD 140,000.00) and accept or decline.         |
|            Reason: Pending offer requires explicit acceptance before expiration.        |
|                                                                                         |
| [ HIGH   ] Prepare for Upcoming Interview                               [ Take Action ] |
|            Scheduled interview on 2026-11-02T14:00. Review round instructions.          |
+-----------------------------------------------------------------------------------------+
| CAREER & PROFILE INSIGHTS                                                               |
| +------------------------------------+  +---------------------------------------------+ |
| | Complete Your Professional Profile |  | Expand Your Skill Catalog                   | |
| | Headline and summary missing.      |  | 2 skills listed. Add 3 more to boost match. | |
| | Update profile ->                  |  | Manage skills ->                            | |
| +------------------------------------+  +---------------------------------------------+ |
+-----------------------------------------------------------------------------------------+
| ACTIVE APPLICATION NEXT STEPS                                                           |
| Staff Software Engineer at TechCorp [ INTERVIEW ]                     View Status ->    |
| Action Required: Review interview confirmation and round requirements.                  |
+-----------------------------------------------------------------------------------------+
```

---

## 3. Implementation Details

```javascript
// frontend/app/user/dashboard/candidate-recommendations.js
const CandidateRecommendations = (function () {
    'use strict';

    const BASE_URL = '/api/v1/recommendations/candidate';

    async function loadAllData() {
        const [actions, insights, steps] = await Promise.all([
            fetchNextActions(),
            fetchCareerInsights(),
            fetchApplicationNextSteps()
        ]);

        renderActions(actions);
        renderInsights(insights);
        renderSteps(steps);
    }

    // Expose init for dashboard integration
    return {
        init: renderRecommendationsWidget,
        evaluateRelevanceScore,
        fetchNextActions,
        fetchCareerInsights,
        fetchApplicationNextSteps
    };
})();
```

---

## 4. Accessibility (WCAG 2.1 AA) Compliance

1. **Color Contrast**: Priority badges use high-contrast color pairings:
   - `URGENT`: Red `#ef4444` background with crisp white text.
   - `HIGH`: Amber `#f59e0b` background with dark `#000000` text for optimal contrast ratio $> 7:1$.
   - `MEDIUM`: Blue `#3b82f6` with white text.
2. **Keyboard Accessibility**: All action buttons and links are navigable via standard keyboard `Tab` and `Enter` key presses.
3. **Screen Readers**: Elements include semantic markup (`<h3>`, `<h4>`, `<p>`) and `aria-label` tags for screen reader navigation.

