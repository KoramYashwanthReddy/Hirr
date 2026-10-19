# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 06: FRONTEND INTEGRATION SPECIFICATION

## 1. Overview

The Module 06 frontend integration provides users with a cohesive, accessible interface for managing recommendation preferences directly within their existing **User Settings** and **Preferences Modal**.

The implementation strictly uses **HTML5, Vanilla CSS, and Vanilla JavaScript (ES6 Modules)**, adhering to HirrApp's design system, typography, colors, and accessibility standards without introducing third-party frontend dependencies.

---

## 2. File Organization

```
src/main/resources/static/
├── app/
│   └── user/
│       └── settings/
│           ├── settings.html                                   # Host page with recommendation row & subview panel
│           ├── settings.js                                     # Settings router & subview controller
│           ├── settings.css                                    # General settings styles
│           └── forms/
│               ├── preferences-modal.html                      # Quick access link to recommendation settings
│               └── recommendation-preferences/
│                   ├── recommendation-preferences.html         # Form markup
│                   ├── recommendation-preferences.css          # Form styling & responsive layout
│                   └── recommendation-preferences.js           # API communication & dynamic interactivity
```

---

## 3. UI Component Breakdown

### 3.1 Recommendation Category Toggles
Provides interactive switch toggles for each supported category:
* Jobs & Opportunities (`JOBS`)
* Companies to Follow (`COMPANIES`)
* People & Peer Networking (`PEOPLE`)
* Skills & Learning Paths (`SKILLS`)
* Career Growth Opportunities (`CAREER_GROWTH`)

Users can toggle individual categories on or off. The form maintains internal synchronization with `enabledCategories` and `excludedCategories`.

### 3.2 Match Score Threshold Slider
A slider control bound between 50% and 95%:
* Dynamic badge display updating live as the slider moves.
* Explanatory helper text explaining that higher thresholds produce higher precision, while lower thresholds yield more exploratory results.

### 3.3 Discovery Pace Selector
Radio-style card selector with visual emphasis:
* **Exploratory**: Broad matching and new career paths.
* **Balanced**: Standard algorithmic blend (Recommended default).
* **Strict**: High-precision matching closely aligned with past roles.

### 3.4 Tag Input Controls
* **Preferred Locations**: Interactive tag input allowing users to add/remove target locations (e.g., `San Francisco`, `Remote`, `London`).
* **Preferred Employment Types**: Multi-select pills for `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`.

### 3.5 Global Expansion & Notification Toggles
* **Cross-border Remote Opportunities**: Toggle to include remote jobs hosted outside the user's country.
* **High-Confidence Match Alerts**: Toggle to receive notifications when a ≥ 85% match is computed.

---

## 4. Interactivity & Lifecycle Management

* **Authentication Context**: Uses `localStorage.getItem('token')` or existing session cookies to authenticate against `/api/v1/recommendations/preferences`.
* **State Preservation**: The form tracks pristine vs dirty state and warns users before navigating away if unsaved changes exist.
* **Loading & Feedback States**:
  - Save button shows a spinning indicator during API calls.
  - Success banner automatically confirms changes and hides after 4 seconds.
  - Validation errors from the backend are parsed and displayed inline.
* **Reset to Defaults**: Includes a "Reset to Defaults" button that prompts for confirmation before issuing `DELETE /api/v1/recommendations/preferences` and reloading standard values.
