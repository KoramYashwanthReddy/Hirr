# Module 26 — API Contract

## 1. Recruiter Offer Delivery & Negotiation API

Base Path: `/api/v1/recruitment/offers` (also aliased to `/api/recruitment/offers`)
Authorization: `hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')`

### 1.1 Deliver Job Offer
* **Endpoint**: `POST /{id}/deliver`
* **Query Params**: `companyId` (Optional; inferred from membership if omitted)
* **Request Body**:
  ```json
  {
    "deliveryChannel": "EMAIL",
    "idempotencyKey": "uuid-v4-or-client-key",
    "recipientEmailOverride": "candidate.personal@example.com",
    "customMessage": "We are thrilled to extend this offer!"
  }
  ```
* **Response**: `200 OK`
  ```json
  {
    "success": true,
    "message": "Offer delivered successfully",
    "data": {
      "id": 1,
      "offerId": 200,
      "companyId": 100,
      "candidateId": 300,
      "deliveryChannel": "EMAIL",
      "recipientEmail": "candidate.personal@example.com",
      "idempotencyKey": "uuid-v4-or-client-key",
      "status": "DELIVERED",
      "providerMessageId": "MSG-998811",
      "isResend": false,
      "attemptTimestamp": "2026-10-29T06:30:00"
    }
  }
  ```

### 1.2 Resend Job Offer
* **Endpoint**: `POST /{id}/resend`
* **Request Body**: Same as deliver. Sets `isResend = true`.

### 1.3 View Delivery History
* **Endpoint**: `GET /{id}/delivery-history`
* **Response**: `200 OK` with `List<OfferDeliveryAttemptDto>`.

### 1.4 View Offer Negotiations
* **Endpoint**: `GET /{id}/negotiations`
* **Response**: `200 OK` with `List<OfferNegotiationProposalDto>`.

### 1.5 Respond to Counterproposal
* **Endpoint**: `POST /negotiations/{proposalId}/respond`
* **Request Body**:
  ```json
  {
    "action": "ACCEPT", // or REJECT, COUNTER
    "reviewNotes": "Approved requested base salary increase."
  }
  ```

### 1.6 Extend Offer Deadline
* **Endpoint**: `POST /{id}/extend-deadline`
* **Request Body**:
  ```json
  {
    "newExpirationDate": "2026-11-15T23:59:59",
    "reason": "Candidate requested extra time due to relocation considerations."
  }
  ```

### 1.7 Rescind / Withdraw Offer
* **Endpoint**: `POST /{id}/withdraw`
* **Request Body**:
  ```json
  {
    "withdrawalReason": "Position headcount closed."
  }
  ```

---

## 2. Candidate Offer Workspace API

Base Path: `/api/v1/candidate/offers` (also aliased to `/api/candidate/offers`)
Authorization: `isAuthenticated()` (Role: `USER`)

### 2.1 List Candidate Offers
* **Endpoint**: `GET /`
* **Query Params**: `page` (default 0), `size` (default 10)
* **Response**: Paginated list of offers extended to authenticated candidate.

### 2.2 Get Offer Details (and record view)
* **Endpoint**: `GET /{id}`
* **Response**: Full sanitized offer detail with negotiation history and deadline status.

### 2.3 Download Offer Document
* **Endpoint**: `GET /{id}/document`
* **Response**: Binary PDF (`application/pdf`) with `Content-Disposition: attachment; filename="Offer-Letter-{id}.pdf"`.

### 2.4 Submit Counterproposal
* **Endpoint**: `POST /{id}/counterproposal`
* **Request Body**:
  ```json
  {
    "proposedBaseSalary": 165000.00,
    "currency": "USD",
    "payPeriod": "ANNUAL",
    "proposedVariableCompensation": 25000.00,
    "proposedSignOnBonus": 10000.00,
    "proposedStartDate": "2026-12-01T09:00:00",
    "comments": "Requesting market rate adjustment."
  }
  ```

### 2.5 Accept Offer
* **Endpoint**: `POST /{id}/accept`
* **Request Body**:
  ```json
  {
    "accepted": true,
    "termsAcknowledged": true
  }
  ```

### 2.6 Decline Offer
* **Endpoint**: `POST /{id}/decline`
* **Request Body**:
  ```json
  {
    "accepted": false,
    "declineReason": "Accepted another position."
  }
  ```

