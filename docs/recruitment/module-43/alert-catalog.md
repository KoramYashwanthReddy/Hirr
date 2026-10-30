# HirrApp Module 43: Recruitment Alert Catalog

## 1. Overview & Severity Tier Taxonomy

Alert definitions in HirrApp follow the standardized enterprise incident taxonomy:
- **SEV 1 (Critical):** Immediate customer-facing outage, data loss risk, or core workflow paralysis. PagerDuty on-call woken immediately.
- **SEV 2 (Major):** Severe workflow degradation, elevated error budget burn, or resource saturation. 15-minute response SLA.
- **SEV 3 (Moderate):** Non-blocking failure, redundancy loss, or localized retry threshold reached. 1-hour response SLA.
- **SEV 4 (Minor / Info):** Early warning or anomalous drift. Addressed during business hours.

---

## 2. Recruitment Operational Alert Rules

### Alert 01: RecruitmentOutboxBacklogSpike
* **Severity:** SEV 2 (Major)
* **Metric:** `hyrrapp.recruitment.outbox.backlog`
* **Condition:** `> 50.0`
* **Evaluation Window:** 120 seconds
* **Data Source:** Micrometer Gauge / `outbox_events` table count where `status = 'PENDING'`
* **Summary:** Recruitment transactional outbox backlog exceeded 50 pending events.
* **Description:** Asynchronous domain events are not being published or consumed in a timely manner. Downstream notification delivery and cache invalidations are stalling.
* **False-Positive Risks:** Brief spikes during bulk candidate import or mass status transitions.
* **Immediate Investigation:**
  1. Inspect `ReliableOutboxEventPublisher` scheduled task logs.
  2. Verify whether message broker or database connections are encountering locking timeouts.
* **Escalation:** SRE Lead and Recruitment Backend Team.
* **Recovery Verification:** Backlog drops below 10 pending events for 2 consecutive minutes.
* **Runbook:** [`incident-runbooks.md#runbook-06-outbox-backlog-growth`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-43/incident-runbooks.md#runbook-06-outbox-backlog-growth)

---

### Alert 02: RecruitmentTransitionConflictSurge
* **Severity:** SEV 2 (Major)
* **Metric:** `hyrrapp.recruitment.transitions.conflicts.rate`
* **Condition:** `> 5.0` conflicts / min
* **Evaluation Window:** 60 seconds
* **Data Source:** Micrometer Counter `hyrrapp.recruitment.transitions.conflicts.total`
* **Summary:** Candidate stage transition conflicts or optimistic lock failures exceeding threshold.
* **Description:** Multiple recruiters or automated pipelines are attempting concurrent conflicting modifications on the same applicant records.
* **False-Positive Risks:** Aggressive candidate status scraping or rapid double-clicking by a recruiter.
* **Immediate Investigation:**
  1. Query `[RECRUITMENT-OP] status=CONFLICT` in structured logs to identify conflicting `applicationId` and `companyId`.
  2. Verify if a bulk pipeline update script is running concurrently with manual recruiter activity.
* **Escalation:** Recruitment Operations and Application Team.
* **Recovery Verification:** Conflict rate drops to zero for > 3 minutes.
* **Runbook:** [`incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-43/incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate)

---

### Alert 03: RecruitmentInterviewBookingCollisions
* **Severity:** SEV 3 (Moderate)
* **Metric:** `hyrrapp.recruitment.interview.conflicts`
* **Condition:** `> 0.0`
* **Evaluation Window:** 60 seconds
* **Data Source:** Micrometer Counter `hyrrapp.recruitment.interview.conflicts.total`
* **Summary:** Interview double-booking collision detected.
* **Description:** Recruiter or automated booking engine attempted to schedule an interview overlapping an existing confirmed interview slot.
* **False-Positive Risks:** Candidate attempting to re-schedule an existing slot simultaneously.
* **Immediate Investigation:** Check interview availability calendar and interviewer schedule.
* **Escalation:** Recruitment Scheduling On-Call.
* **Recovery Verification:** Conflict resolved without duplicate bookings in database.
* **Runbook:** [`incident-runbooks.md#runbook-07-repeated-event-consumer-failures`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-43/incident-runbooks.md#runbook-07-repeated-event-consumer-failures)

---

### Alert 04: RecruitmentApplicationSubmissionFailureRate
* **Severity:** SEV 2 (Major)
* **Metric:** `hyrrapp.recruitment.application.submissions.failure_rate`
* **Condition:** `> 10.0%` of submissions failing
* **Evaluation Window:** 180 seconds
* **Data Source:** Micrometer Counter ratio of `outcome != 'success'` to total submissions.
* **Summary:** Candidate application submission failure rate exceeds 10%.
* **Description:** Candidates are facing unexpected validation rejections, document storage failures, or database constraint violations when applying.
* **False-Positive Risks:** Job post closed or deadline expired with sudden influx of late submissions.
* **Immediate Investigation:**
  1. Check structured logs for `[RECRUITMENT-OP] operation=APPLICATION_SUBMISSION | status=ERROR`.
  2. Inspect dynamic job form validation errors for schema mismatches.
* **Escalation:** SRE On-Call and Candidate Experience Lead.
* **Recovery Verification:** Submission success rate returns above 98% for 5 minutes.
* **Runbook:** [`incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-43/incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate)

---

### Alert 05: RecruitmentOfferProcessingFailure
* **Severity:** SEV 1 (Critical)
* **Metric:** `hyrrapp.recruitment.offers.failures`
* **Condition:** `> 0.0`
* **Evaluation Window:** 60 seconds
* **Data Source:** Micrometer Counter `hyrrapp.recruitment.offers.total` with `outcome = 'ERROR'`
* **Summary:** Critical failure during job offer generation, approval, or acceptance.
* **Description:** High-impact legal or transactional failure during final candidate offer letter creation or signing.
* **False-Positive Risks:** Candidate declining an offer legitimately (classified as `DECLINED`, not `ERROR`).
* **Immediate Investigation:**
  1. Review error logs for `[RECRUITMENT-OP] operation=offer_* | status=ERROR`.
  2. Inspect offer letter template generator or signature document storage.
* **Escalation:** SRE Critical Incident Response & Executive Hiring On-Call.
* **Recovery Verification:** Offer operations complete with HTTP 200 without rollback.
* **Runbook:** [`incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-43/incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate)

