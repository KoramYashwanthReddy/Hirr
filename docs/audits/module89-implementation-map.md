# Module 89 — Customer Satisfaction, Customer Effort & Repeat-Contact Analytics
## Architectural Invariants and Implementation Map

**Roadmap Reference**: Phase 18 (Customer Success & Quality Assurance), Module 89 of 120  
**Status**: ACTIVE  
**Package**: `com.hyrrapp.modules.support.experience`  
**Migration Version**: `V295_3`  

---

### 1. Invariants and Boundaries

1. **Frozen Roadmap Integrity**:
   - Module 89 specifically and exclusively owns customer satisfaction measurement (CSAT), customer effort measurement (CES), post-resolution feedback surveys, invitation management, repeat-contact detection, and customer experience analytics.
   - Module 88 (Support Quality Reviews, Agent Scorecards) and Module 90 (Quality Improvement Plans, Agent Coaching) remain strictly separate.
   - No duplicate ticket platform, coaching engine, or shadow customer database is introduced.

2. **Canonical Grounding & Evidence Integrity**:
   - Feedback invitations and responses are grounded in canonical tickets (`support_tickets(public_reference)` and `support_tickets(id)`).
   - Customer and tenant relationships strictly respect `users(id)` and `companies(id)`.
   - Dispatch integrations reuse canonical `NotificationService`.

3. **Deterministic Metric Formulas & Denominator Integrity**:
   - **Response Rate**:
     $$\text{Response Rate} = \left(\frac{\text{Eligible Completed Responses}}{\text{Eligible Sent Invitations}}\right) \times 100$$
     - Safe against division-by-zero: when denominator is 0, metric returns `null` or 0.0 with clear empty-state indication.
   - **Repeat-Contact Rate**:
     $$\text{Repeat-Contact Rate} = \left(\frac{\text{Eligible Repeat Contacts}}{\text{Eligible Customer Contacts}}\right) \times 100$$
     - **A repeat contact is NOT automatically a resolution failure.** Customers may legitimately reach out with new questions, follow-ups, or changed circumstances.
   - **Normalized CSAT**:
     $$\text{Normalized CSAT} = \left(\frac{\text{Raw Score} - \text{Scale Min}}{\text{Scale Max} - \text{Scale Min}}\right) \times 100$$
   - **Normalized CES with Direction Awareness**:
     - When `HIGHER_IS_EASIER`: $\text{Normalized} = \left(\frac{\text{Raw} - \text{Min}}{\text{Max} - \text{Min}}\right) \times 100$
     - When `HIGHER_IS_MORE_EFFORT`: $\text{Normalized} = \left(\frac{\text{Max} - \text{Raw}}{\text{Max} - \text{Min}}\right) \times 100$

4. **Immutable Published Survey Snapshots**:
   - Once a survey version is published, it becomes immutable.
   - Existing invitations and responses bind permanently to the published snapshot (`formSnapshotJson`) to protect historical audit integrity.

5. **Auditor Zero-Mutation Guard**:
   - `ROLE_SUPPORT_AUDITOR` is strictly READ-ONLY across all customer experience surfaces.
   - Auditors can inspect surveys, invitations, responses, repeat contacts, trends, and audit events.
   - Mutating actions (`createSurvey`, `publishSurvey`, `createInvitation`, `cancelInvitation`, `submitFeedback`, `correctRepeatContact`) are strictly prohibited for auditors.

6. **Privacy & Data Minimization**:
   - Free-text qualitative comments are protected from generic aggregate viewers; only authorized support managers, leads, and customer success managers with `canViewDetailedFeedbackComments()` can inspect verbatim customer comments.
   - Secure invitation tokens are generated using cryptographically secure random bytes and stored as SHA-256 hashes. Plaintext tokens are never logged or stored.

---

### 2. Database Schema Components (`V295_3`)

| Table Name | Entity | Description |
| :--- | :--- | :--- |
| `cx_surveys` | `SurveyEntity` | Configurable customer feedback survey definitions and metadata |
| `cx_survey_versions` | `SurveyVersionEntity` | Immutable versioned snapshots of published surveys |
| `cx_survey_questions` | `SurveyQuestionEntity` | Question items, types (CSAT, CES, single choice, text), scales, and directions |
| `cx_survey_options` | `SurveyOptionEntity` | Discrete labeled choice options with score weightings |
| `cx_feedback_invitations` | `FeedbackInvitationEntity` | Post-resolution survey invitation records, tokens, channels, and lifecycle states |
| `cx_feedback_responses` | `FeedbackResponseEntity` | Persisted customer responses, raw & normalized scores, and optional feedback |
| `cx_question_responses` | `FeedbackQuestionResponseEntity` | Granular per-question answers, numeric scores, and dimension classifications |
| `cx_repeat_contacts` | `RepeatContactEntity` | Detected repeat contacts with multi-dimensional matching provenance |
| `cx_repeat_contact_corrections`| `RepeatContactCorrectionEntity` | Audited manual corrections of repeat-contact classifications |
| `cx_audit_events` | `CustomerExperienceAuditEventEntity` | Comprehensive audit trail of all CX operations and status transitions |

