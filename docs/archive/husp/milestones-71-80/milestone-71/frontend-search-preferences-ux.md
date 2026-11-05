# Hirr Unified Search Platform (HUSP) — Module 71
## Frontend Search Preferences UX and Integration

### 1. User Interface Components in `search.html`

The frontend search interface is enriched with an intuitive, accessible search preferences suite:

1. **Toolbar Trigger & Activity Dot**:
   - Element: `#srch-btn-open-preferences`
   - Child: `#srch-pref-status-dot` (green dot when personalization is enabled, grayed when disabled).
   - Label: `Preferences` with tooltip indicating active relevance tuning.

2. **Personalization Status Banner**:
   - Element: `#srch-personalization-banner`
   - Dynamically displays active tuning summary: e.g., *"Results tuned by your preferences (locations: Bengaluru | skills: Java, Spring Boot)"*.
   - Includes quick one-click toggle button (`#srch-pref-banner-toggle-btn`) and *"Edit Preferences"* button.

3. **Preference Configuration Modal**:
   - Element: `#srch-preferences-modal`
   - Contains:
     - Master switch: `#srch-pref-master-toggle`
     - 6 Tabbed panels:
       - `tab-pref-location`: Locations list, 100% remote toggle, location weight slider.
       - `tab-pref-employment`: Employment types checkboxes, target experience range inputs, weight sliders.
       - `tab-pref-skills`: Preferred skills input, core/required skills, skill weight slider.
       - `tab-pref-industry`: Industries & departments inputs, weight slider.
       - `tab-pref-presentation`: Default sort order, default page size, default domain, sidebar open default.
       - `tab-pref-preview`: Live simulation scorecard showing baseline score, additive boost, final score, and explainable reasons list.
     - Action buttons: "Save Preferences", "Save All", and "Reset to Defaults".

### 2. Result Badging

Results that received a positive personalization boost display a subtle, non-intrusive badge:
```html
<span class="srch-personalized-badge" title="Boosted by +4.5 based on your saved preferences">✨ Personalized (+4.5)</span>
```
This gives users immediate transparency into why certain positions rank near the top without altering or obscuring canonical job and candidate information.

