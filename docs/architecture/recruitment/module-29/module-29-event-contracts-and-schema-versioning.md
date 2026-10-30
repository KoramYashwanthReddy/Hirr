# Module 29: Event Contracts & Schema Versioning

## 1. Canonical Recruitment Domain Event Catalog
Module 29 registers 15 canonical event types in `DomainEventCatalog.java`:

| Event Code | Event Type | Target Topic | Aggregate Type | Payload Contract |
| :--- | :--- | :--- | :--- | :--- |
| `EVT-DEC-001` | `hiring.decision.recorded` | `hyrrapp.recruitment.decisions.v1` | `HIRING_DECISION` | `HiringDecisionEventPayload` |
| `EVT-DEC-002` | `hiring.decision.approved` | `hyrrapp.recruitment.decisions.v1` | `HIRING_DECISION` | `HiringDecisionEventPayload` |
| `EVT-OFR-001` | `job.offer.generated` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-OFR-002` | `job.offer.approved` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-OFR-003` | `job.offer.delivered` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-OFR-004` | `job.offer.accepted` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-OFR-005` | `job.offer.rejected` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-OFR-006` | `job.offer.expired` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-OFR-007` | `job.offer.revision.requested` | `hyrrapp.recruitment.offers.v1` | `JOB_OFFER` | `JobOfferEventPayload` |
| `EVT-PRH-001` | `pre.hire.verification.initiated` | `hyrrapp.recruitment.prehire.v1` | `PRE_HIRE_WORKFLOW` | `PreHireVerificationEventPayload` |
| `EVT-PRH-002` | `pre.hire.evidence.submitted` | `hyrrapp.recruitment.prehire.v1` | `PRE_HIRE_WORKFLOW` | `PreHireVerificationEventPayload` |
| `EVT-PRH-003` | `pre.hire.verification.completed` | `hyrrapp.recruitment.prehire.v1` | `PRE_HIRE_WORKFLOW` | `PreHireVerificationEventPayload` |
| `EVT-PRH-004` | `final.hiring.confirmed` | `hyrrapp.recruitment.prehire.v1` | `PRE_HIRE_WORKFLOW` | `PreHireVerificationEventPayload` |
| `EVT-COM-001` | `recruitment.communication.sent` | `hyrrapp.recruitment.communications.v1` | `RECRUITMENT_COMMUNICATION` | `RecruitmentCommunicationEventPayload` |
| `EVT-COM-002` | `recruitment.communication.delivered` | `hyrrapp.recruitment.communications.v1` | `RECRUITMENT_COMMUNICATION` | `RecruitmentCommunicationEventPayload` |

## 2. Schema Evolution & Compatibility Rules
1. **Additive Compatibility (`BACKWARD_ADDITIVE`)**:
   - New fields may only be added as optional/nullable with safe defaults.
   - Fields must never be renamed or deleted in the same schema version.
   - Consumer payloads use `@JsonIgnoreProperties(ignoreUnknown = true)` to ensure forward compatibility with unseen producer fields.
2. **Data Minimization & PII Protection**:
   - Payloads contain authoritative identifiers (`decisionId`, `offerId`, `workflowId`, `companyId`, `candidateUserId`), status transitions, and audit timestamps.
   - Raw credentials, passwords, medical records, or unredacted tax documents are strictly prohibited from event payloads.

