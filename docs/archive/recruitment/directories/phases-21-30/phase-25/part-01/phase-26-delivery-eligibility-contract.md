# Module 25: Module 26 Delivery Eligibility Contract

## 1. Downstream Handoff Architecture

Module 25 is responsible for creating, validating, approving, and generating the formal employment offer agreement. However, delivering the offer to the candidate (via email, portal notification, and electronic signature workflows) is the responsibility of **Module 26: Offer Delivery, E-Signature & Candidate Response Engine**.

To establish an explicit boundary and prevent invalid, draft, or unapproved offers from being communicated to candidates, Module 25 exposes a dedicated contract:
`GET /api/v1/recruitment/offers/{id}/delivery-eligibility`

---

## 2. Delivery Eligibility Response DTO

The DTO `OfferDeliveryEligibilityResponse` provides complete pre-flight verification:

```java
public class OfferDeliveryEligibilityResponse {
    private Long offerId;
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long candidateId;
    private String candidateName;
    private String recipientEmail;
    private OfferStatus offerStatus;
    private boolean eligibleForDelivery;
    private List<String> blockers;
    private Long offerLetterDocumentId;
    private LocalDateTime expirationDate;
}
```

---

## 3. Strict Delivery Invariants & Blocker Rules

An offer is marked `eligibleForDelivery = true` if and only if **all** of the following conditions are satisfied:

| Precondition | Verification Rule | Blocker Message if Violated |
| :--- | :--- | :--- |
| **Approval State** | `offer.status == OfferStatus.APPROVED` | `"Offer status must be APPROVED to extend to candidate (current status: %s)"` |
| **Lineage State** | `offer.isSuperseded == false` | `"Offer has been superseded by a newer version and cannot be delivered"` |
| **Document State** | `offer.offerLetterDocumentId != null` | `"Offer letter document has not been generated yet. Please generate document first."` |
| **Expiration State** | `expirationDate == null || expirationDate.isAfter(now)` | `"Offer has expired on %s and cannot be extended without renewal"` |
| **Recipient State** | Candidate email is present and non-empty | `"Candidate email is missing; cannot deliver offer letter"` |

---

## 4. Contract Verification Flow

```mermaid
sequenceDiagram
    autonumber
    actor RecruiterOrEngine as Module 26 / Recruiter
    participant Controller as JobOfferController
    participant Service as JobOfferServiceImpl
    participant OfferRepo as JobOfferRepository
    participant AppRepo as JobApplicationRepository

    RecruiterOrEngine->>Controller: GET /api/v1/recruitment/offers/{id}/delivery-eligibility
    Controller->>Service: getDeliveryEligibility(companyId, id, username)
    Service->>OfferRepo: findById(id)
    Service->>AppRepo: findById(offer.getApplicationId())
    
    alt Ineligible (e.g. status=DRAFT, no document)
        Service-->>Controller: Response(eligible=false, blockers=["Must be APPROVED", "Document not generated"])
        Controller-->>RecruiterOrEngine: 200 OK (eligible=false)
    else Fully Eligible
        Service-->>Controller: Response(eligible=true, blockers=[], documentId=999, recipient="candidate@example.com")
        Controller-->>RecruiterOrEngine: 200 OK (eligible=true)
    end
```

