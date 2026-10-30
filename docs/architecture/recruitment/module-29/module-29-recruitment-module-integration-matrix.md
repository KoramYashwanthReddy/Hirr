# Module 29: Recruitment Module Integration Matrix

## 1. Domain Service Emission Points & Mappings

| Source Service | Business Operation | Event Type Emitted | Aggregate Type | Target Topic |
| :--- | :--- | :--- | :--- | :--- |
| `HiringDecisionEngineImpl` (Module 24) | Decision submitted | `HIRING_DECISION_RECORDED` | `HIRING_DECISION` | `hyrrapp.recruitment.decisions.v1` |
| `HiringDecisionEngineImpl` (Module 24) | Decision approved | `HIRING_DECISION_APPROVED` | `HIRING_DECISION` | `hyrrapp.recruitment.decisions.v1` |
| `JobOfferServiceImpl` (Module 25) | Offer draft submitted | `JOB_OFFER_GENERATED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `JobOfferServiceImpl` (Module 25) | Offer approved | `JOB_OFFER_APPROVED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `JobOfferServiceImpl` (Module 25) | Offer revision returned | `JOB_OFFER_REVISION_REQUESTED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `OfferDeliveryAndNegotiationServiceImpl` (Module 26) | Offer delivered to candidate | `JOB_OFFER_DELIVERED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `OfferDeliveryAndNegotiationServiceImpl` (Module 26) | Candidate accepts offer | `JOB_OFFER_ACCEPTED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `OfferDeliveryAndNegotiationServiceImpl` (Module 26) | Candidate declines offer | `JOB_OFFER_REJECTED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `OfferDeliveryAndNegotiationServiceImpl` (Module 26) | Deadline expired | `JOB_OFFER_EXPIRED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `OfferDeliveryAndNegotiationServiceImpl` (Module 26) | Candidate counterproposal | `JOB_OFFER_REVISION_REQUESTED` | `JOB_OFFER` | `hyrrapp.recruitment.offers.v1` |
| `PreHireVerificationAndConfirmationServiceImpl` (Module 27) | Pre-hire workflow created | `PRE_HIRE_VERIFICATION_INITIATED` | `PRE_HIRE_WORKFLOW` | `hyrrapp.recruitment.prehire.v1` |
| `PreHireVerificationAndConfirmationServiceImpl` (Module 27) | Candidate uploads evidence | `PRE_HIRE_EVIDENCE_SUBMITTED` | `PRE_HIRE_WORKFLOW` | `hyrrapp.recruitment.prehire.v1` |
| `PreHireVerificationAndConfirmationServiceImpl` (Module 27) | Mandatory checks pass | `PRE_HIRE_VERIFICATION_COMPLETED` | `PRE_HIRE_WORKFLOW` | `hyrrapp.recruitment.prehire.v1` |
| `PreHireVerificationAndConfirmationServiceImpl` (Module 27) | Final hiring confirmation | `FINAL_HIRING_CONFIRMED` | `PRE_HIRE_WORKFLOW` | `hyrrapp.recruitment.prehire.v1` |
| `RecruitmentCommunicationServiceImpl` (Module 28) | Message sent | `RECRUITMENT_COMMUNICATION_SENT` | `RECRUITMENT_COMMUNICATION` | `hyrrapp.recruitment.communications.v1` |
| `RecruitmentCommunicationServiceImpl` (Module 28) | Message delivered | `RECRUITMENT_COMMUNICATION_DELIVERED` | `RECRUITMENT_COMMUNICATION` | `hyrrapp.recruitment.communications.v1` |

