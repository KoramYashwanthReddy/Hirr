# MODULE 24: TAX API SPECIFICATION

---

### 1. Customer & Company Tax APIs

Base Path: `/api/v1/billing/customer/tax`

#### 1.1 Retrieve Tax Profile
- **Method**: `GET /profile`
- **Security**: Authenticated user / Company owner or admin
- **Query Params**:
  - `billingAccountId` (optional)
  - `companyId` (optional)
- **Response**:
  ```json
  {
    "success": true,
    "message": "Tax profile retrieved successfully",
    "data": {
      "id": 1,
      "billingAccountId": 100,
      "legalName": "HirrApp Enterprise Customer",
      "countryCode": "IN",
      "stateRegionCode": "TG",
      "city": "Hyderabad",
      "postalCode": "500032",
      "maskedTaxId": "36AA****1Z8",
      "taxIdType": "GSTIN",
      "taxRegistrationStatus": "VERIFIED",
      "customerClassification": "BUSINESS_B2B",
      "exemptionCertificateNumber": null
    }
  }
  ```

#### 1.2 Update Tax Profile
- **Method**: `PUT /profile`
- **Request Body**:
  ```json
  {
    "legalName": "Acme Global Solutions Pvt Ltd",
    "countryCode": "IN",
    "stateRegionCode": "TG",
    "city": "Hyderabad",
    "postalCode": "500081",
    "addressLine1": "Hitec City Road, Mindspace",
    "taxId": "36AAACH1234F1Z8",
    "taxIdType": "GSTIN",
    "customerClassification": "BUSINESS_B2B"
  }
  ```

#### 1.3 Preview Tax Quote
- **Method**: `POST /preview`
- **Request Body**:
  ```json
  {
    "billingAccountId": 100,
    "grossAmount": 1000.00,
    "discountAmount": 100.00,
    "currency": "INR",
    "categoryCode": "STANDARD_SERVICES"
  }
  ```
- **Response**:
  ```json
  {
    "success": true,
    "message": "Tax calculation quote generated",
    "data": {
      "calculationReference": "TAX-CALC-A1B2C3D4E5F6",
      "jurisdictionCode": "IN-TG",
      "pricingMode": "TAX_EXCLUSIVE",
      "grossAmount": 1000.00,
      "discountAmount": 100.00,
      "taxableAmount": 900.00,
      "effectiveTaxRate": 18.0000,
      "totalTaxAmount": 162.00,
      "finalTotalAmount": 1062.00,
      "components": [
        { "componentName": "CGST", "rate": 9.0000, "taxAmount": 81.00 },
        { "componentName": "SGST", "rate": 9.0000, "taxAmount": 81.00 }
      ]
    }
  }
  ```

---

### 2. Super Admin Tax Configuration Console APIs

Base Path: `/api/v1/billing/admin/tax`  
Security: `hasAnyRole('ADMIN', 'SUPER_ADMIN')`

| Endpoint | Method | Description |
| :--- | :--- | :--- |
| `/jurisdictions` | `GET` | List all configured jurisdictions |
| `/jurisdictions/{code}` | `GET` | Get jurisdiction configuration details |
| `/jurisdictions` | `POST` | Create new supported tax jurisdiction |
| `/jurisdictions/{id}` | `PUT` | Update tax jurisdiction settings |
| `/rules` | `GET` | List tax rules (filterable by jurisdiction & status) |
| `/rules/{id}` | `GET` | Retrieve rule details with component breakdowns |
| `/rules` | `POST` | Create draft tax rule with components |
| `/rules/{id}/publish` | `POST` | Validate and publish draft rule |
| `/rules/{id}/retire` | `POST` | Retire active rule (sets effectiveTo to current time) |
| `/simulate` | `POST` | Run non-persisted calculation simulation sandbox |
| `/metrics` | `GET` | Get operational tax metrics and breakdown by jurisdiction |
