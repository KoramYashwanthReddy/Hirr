# Module 17 — Frontend Integration Report

## 1. Recruiter Screening Workspace

The recruiter screening interface is implemented in Vanilla JavaScript, HTML5, and CSS:
- **Location**: `src/main/resources/static/app/recruiter/screening/`
  - `screening.html`: Screening review dashboard, criteria management modal, and scorecards.
  - `screening.css`: Visual styling for score indicators, recommendation badges, and criteria items.
  - `screening.js`: Interactive controller logic.
  - `screening.api.js`: REST client for screening endpoints.

---

## 2. Frontend Client (`screening.api.js`)

The `screeningApi` object provides clean asynchronous methods connecting the recruiter UI to backend endpoints:

```javascript
export const screeningApi = {
    // Fetches the recruiter's screening queue
    async getScreeningQueue(params = {}) { ... },

    // Fetches active screening criteria for a job
    async getCriteria(jobId) { ... },

    // Configures or updates screening criteria
    async configureCriteria(jobId, criteriaDto) { ... },

    // Fetches existing assessment for an application
    async getAssessment(applicationId) { ... },

    // Submits completed or draft screening scorecard
    async submitScreening(data) { ... },

    // Runs automated qualification rules evaluation
    async evaluateApplication(applicationId) {
        return await apiClient.request(`/api/recruitment/screening/applications/${applicationId}/evaluate`, {
            method: 'POST'
        });
    }
};
```

---

## 3. User Experience & Status Differentiation

The UI cleanly differentiates among the five canonical evaluation outcomes:
1. **`PASS`**: Green badge indicating candidate meets all requirements and achieves the passing threshold.
2. **`FAIL`**: Red badge with detailed breakdown of failed mandatory criteria or score deficiency.
3. **`INCOMPLETE`**: Amber badge highlighting missing candidate profile credentials (`missingData=true`) with prompts to request additional info.
4. **`NEEDS_REVIEW`**: Blue badge indicating credentials requiring human equivalence review.
5. **`NOT_STARTED` / `IN_PROGRESS`**: Neutral indicators for unreviewed or draft evaluations.

