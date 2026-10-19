# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 07: FRONTEND TRACKING INTEGRATION SPECIFICATION

## 1. Overview

The Module 07 frontend integration establishes automatic, low-overhead recommendation tracking using native browser capabilities:
1. `src/main/resources/static/js/components/recommendation-tracker.js`: Core tracking component.
2. `src/main/resources/static/app/user/jobs/jobs.api.js`: Extended API client with tracking methods.
3. `src/main/resources/static/app/user/jobs/jobs.js`: Integrated DOM observation, click tracking, and business action capture.

---

## 2. Tracking Lifecycle & Viewport Observation

```
[DOM Mount / Feed Render]
         │
         ▼
attach `data-rec-target-id`, `data-rec-category`, `data-rec-placement`
         │
         ▼
`recommendationTracker.observeElements(container)`
         │
         ▼
[User Scrolls Feed into Viewport]
         │
         ▼
IntersectionObserver triggers when `intersectionRatio >= 0.5`
         │
         ▼
Deduplicate against session Set -> unobserve DOM element -> push to buffer
         │
         ▼
[Debounce Timer (1500ms) or Buffer >= 10 items]
         │
         ▼
POST /api/v1/recommendations/tracking/impressions/batch
```

---

## 3. Interaction & Business Event Hooking

* **Card Click**: When user clicks a recommendation card (`window.enterSplitView`), `recommendationTracker.trackClick('JOBS', jobId)` records `JOB_RECOMMENDATION_CLICKED`.
* **Job Saved**: When user bookmarks a job (`window.toggleSaveJob`), `recommendationTracker.trackBusinessAction('JOB_SAVED', 'JOBS', jobId)` records the bookmark action.
* **Job Unsaved**: When user removes a bookmark, `recommendationTracker.trackBusinessAction('JOB_UNSAVED', 'JOBS', jobId)` records the removal.
* **Job Dismissed**: When user dismisses a card (`window.dismissJob`), `recommendationTracker.trackBusinessAction('JOB_DISMISSED', 'JOBS', jobId)` records suppression.
* **Graceful Degradation**: All tracking network calls run asynchronously in non-blocking try-catch blocks. Network delays or analytics failures never impede the user's primary navigation or action.
