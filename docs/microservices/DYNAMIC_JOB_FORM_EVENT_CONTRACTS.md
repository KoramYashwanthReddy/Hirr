# Dynamic Job Form Event Contracts & Protection Boundaries

### 1. Architectural Invariant
The Dynamic Job Form Engine enables custom application questions per job posting. Because application submissions constitute legal and compliance records, strict event boundaries are enforced:
1. **Form Version Immutability:** Publishing a form version creates an immutable snapshot identified by `formVersionId`.
2. **Submission Version Pinning:** Every `ApplicationSubmitted` event binds to the exact `formVersionId` active when the candidate submitted.
3. **Historical Isolation:** Historical candidate answers are never re-evaluated or re-validated against newer form versions.

### 2. Contract Guards (`DynamicJobFormEventGuard.java`)
* `validateJobPublishedEvent`: Validates that `job.published` events bind an active `formVersionId`.
* `validateFormVersionPublishedEvent`: Validates that `job.form.version.published` events contain valid versioning metadata.
* `validateApplicationSubmittedEvent`: Ensures applications link `applicationId`, `jobId`, and `formVersionId` while protecting candidate PII.
* `verifyHistoricalSubmissionIntegrity`: Invariant check ensuring historical submissions are preserved.\n