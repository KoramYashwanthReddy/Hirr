# Module 25: API Contract Reference

## 1. Overview & Base URIs

All endpoints are dual-mapped for legacy and versioned API clients:
- Base URI: `/api/recruitment/offers` and `/api/v1/recruitment/offers`
- Security: JWT Bearer Token required
- Header: `X-Company-Id` (optional for multi-company users, inferred from active company membership)

---

## 2. Endpoint Specifications

### 2.1 Validate Proposed Compensation
`POST /api/v1/recruitment/offers/validate`
- **Request Body**: `CompensationValidationRequest`
  ```json
  {
    "jobId": 1000,
    "baseSalary": 165000.00,
    "currency": "USD",
    "payPeriod": "ANNUAL",
    "signOnBonus": 10000.00,
    "variableCompensation": 15000.00,
    "expirationDate": "2026-11-15T18:00:00"
  }
  ```
- **Response**: `ApiResponse<CompensationValidationResult>`
  ```json
  {
    "success": true,
    "message": "Compensation validation completed successfully",
    "data": {
      "valid": true,
      "requiresException": false,
      "totalTargetCompensation": 190000.00,
      "violations": []
    }
  }
  ```

### 2.2 Create / Update Draft Offer
`POST /api/v1/recruitment/offers/draft`
- **Request Body**: `JobOfferCreateRequest`
- **Response**: `ApiResponse<JobOfferDto>` (status: `DRAFT`)

### 2.3 Submit Offer for Review
`POST /api/v1/recruitment/offers`
- **Request Body**: `JobOfferCreateRequest`
- **Response**: `ApiResponse<JobOfferDto>` (status: `SUBMITTED` or `APPROVED`)

### 2.4 Approve Offer
`POST /api/v1/recruitment/offers/{id}/approve`
- **Authority**: `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`
- **Request Body**: `JobOfferApprovalRequest`
  ```json
  {
    "approved": true,
    "approvalNotes": "Approved by Finance & VP"
  }
  ```
- **Response**: `ApiResponse<JobOfferDto>` (status: `APPROVED`)

### 2.5 Reject Offer
`POST /api/v1/recruitment/offers/{id}/reject`
- **Request Body**: `{"reason": "Budget cap reached"}`
- **Response**: `ApiResponse<JobOfferDto>` (status: `REJECTED`)

### 2.6 Return for Revision
`POST /api/v1/recruitment/offers/{id}/return`
- **Request Body**: `{"reason": "Reduce sign-on bonus to 5k"}`
- **Response**: `ApiResponse<JobOfferDto>` (status: `RETURNED_FOR_REVISION`)

### 2.7 Supersede Offer
`POST /api/v1/recruitment/offers/{id}/supersede`
- **Request Body**: `JobOfferCreateRequest`
- **Response**: `ApiResponse<JobOfferDto>` (old offer marked `SUPERSEDED`, new offer returned)

### 2.8 Generate Offer Document PDF
`POST /api/v1/recruitment/offers/{id}/document`
- **Response**: `ApiResponse<JobOfferDto>` (updated with `offerLetterDocumentId`)

### 2.9 Download Offer Document PDF
`GET /api/v1/recruitment/offers/{id}/document`
- **Response**: `200 OK` with binary `application/pdf`, `Content-Disposition: attachment; filename="Employment_Offer_...pdf"`

### 2.10 Get Offer by ID
`GET /api/v1/recruitment/offers/{id}`
- **Response**: `ApiResponse<JobOfferDto>`

### 2.11 Get Active Offer for Application
`GET /api/v1/recruitment/offers/applications/{applicationId}`
- **Response**: `ApiResponse<JobOfferDto>` (active, non-superseded offer)

### 2.12 Get Offer Action History
`GET /api/v1/recruitment/offers/{id}/history`
- **Response**: `ApiResponse<List<JobOfferActionDto>>`

### 2.13 Get Pending Approvals
`GET /api/v1/recruitment/offers/pending?page=0&size=10`
- **Response**: `ApiResponse<PageResponse<JobOfferDto>>`

### 2.14 Check Delivery Eligibility (Module 26 Contract)
`GET /api/v1/recruitment/offers/{id}/delivery-eligibility`
- **Response**: `ApiResponse<OfferDeliveryEligibilityResponse>`

### 2.15 List Offers (Paginated)
`GET /api/v1/recruitment/offers?status=APPROVED&page=0&size=10`
- **Response**: `ApiResponse<PageResponse<JobOfferDto>>`

