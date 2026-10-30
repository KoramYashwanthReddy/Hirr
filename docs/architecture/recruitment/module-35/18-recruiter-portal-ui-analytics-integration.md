# Recruiter Portal UI Analytics Integration

## 1. Frontend Architecture

The Recruiter Portal analytics module resides in `src/main/resources/static/app/recruiter/analytics/`:

```
src/main/resources/static/app/recruiter/analytics/
├── analytics.html         # Responsive dashboard layout, KPI cards, funnel chart
├── analytics.css          # Styling, grid, typography, cards
├── analytics.js           # DOM manipulation, event listeners, export triggering
└── analytics.api.js       # Client API connector to backend endpoints
```

## 2. Elimination of Fake Hardcoded Data

Previous versions returned static mocked numbers (`applications: 184, screened: 86...`). Module 35 fully replaced all fake data with authentic backend REST integrations:
- `analyticsApi.getAnalytics(period)` calls `/api/recruiter/analytics?period=...`.
- KPIs (`an-apps`, `an-screened`, `an-int`, `an-offers`, `an-hires`) update reactively based on authentic company metrics.
- Conversion percentages (`an-cr-app-screen`, `an-cr-screen-int`, `an-cr-int-offer`, `an-cr-offer-hire`) render actual pipeline performance.
- Efficiency benchmarks (`an-tts`, `an-tth`) render true median durations.
- The "Export CSV" button triggers direct streaming file downloads.

