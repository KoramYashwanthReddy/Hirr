# Module 26: Centralized Entitlement Engine API Specification

## 1. Customer Entitlement Endpoints

### 1.1 Get Customer Entitlements Summary
- **Endpoint**: `GET /api/v1/billing/customer/entitlements/summary` (or `/me`)
- **Access**: `isAuthenticated()`
- **Query Parameters**:
  - `billingAccountId` (optional)
  - `companyId` (optional)
- **Response**: `ApiResponse<AccountEntitlementsSummaryDto>`

### 1.2 Evaluate Entitlement Request
- **Endpoint**: `POST /api/v1/billing/customer/entitlements/evaluate`
- **Access**: `isAuthenticated()`
- **Request Body**:
  ```json
  {
    "billingAccountId": 501,
    "companyId": 10,
    "featureCode": "JOB_POSTINGS",
    "currentUsage": 12
  }
  ```
- **Response**: `ApiResponse<EntitlementDecisionDto>`
  ```json
  {
    "success": true,
    "message": "Entitlement evaluated successfully",
    "data": {
      "featureCode": "JOB_POSTINGS",
      "featureName": "Active Job Postings",
      "decision": "ALLOWED",
      "allowed": true,
      "reasonCode": "ENTITLED_BY_PLAN",
      "message": "Permitted within plan quota of 50.",
      "valueType": "NUMERIC",
      "effectiveBoolean": true,
      "effectiveLimit": 50,
      "currentUsage": 12,
      "billingAccountId": 501,
      "subscriptionId": 301,
      "subscriptionStatus": "ACTIVE",
      "planVersionId": 401,
      "source": "PLAN"
    }
  }
  ```

### 1.3 Pre-flight Feature Check
- **Endpoint**: `GET /api/v1/billing/customer/entitlements/check`
- **Query Parameters**:
  - `feature` (required): Feature code
  - `billingAccountId` (optional)
  - `companyId` (optional)
- **Response**: `ApiResponse<EntitlementDecisionDto>`

### 1.4 Quota Limit Inspection
- **Endpoint**: `GET /api/v1/billing/customer/entitlements/limits/{featureCode}`
- **Query Parameters**:
  - `billingAccountId` (optional)
  - `companyId` (optional)
  - `currentUsage` (optional)
- **Response**: `ApiResponse<EntitlementDecisionDto>`

---

## 2. Super Admin Governance Endpoints

### 2.1 Get Catalog Definitions
- **Endpoint**: `GET /api/v1/billing/admin/entitlements/catalog`
- **Access**: `hasRole('SUPER_ADMIN')`
- **Response**: `ApiResponse<List<EntitlementDefinitionDto>>`

### 2.2 Upsert Catalog Definition
- **Endpoint**: `POST /api/v1/billing/admin/entitlements/definitions`
- **Access**: `hasRole('SUPER_ADMIN')`
- **Request Body**:
  ```json
  {
    "featureCode": "RESUME_PARSING",
    "featureName": "Automated Resume Parsing",
    "description": "NLP resume parsing capability",
    "category": "CANDIDATE_SOURCING",
    "valueType": "BOOLEAN",
    "defaultBoolean": false,
    "isActive": true
  }
  ```
- **Response**: `ApiResponse<EntitlementDefinitionDto>`

### 2.3 Diagnostic Entitlement Evaluation
- **Endpoint**: `POST /api/v1/billing/admin/entitlements/evaluate`
- **Access**: `hasRole('SUPER_ADMIN')`
- **Request Body**: `EvaluateEntitlementRequest`
- **Response**: `ApiResponse<EntitlementDecisionDto>`

### 2.4 Administrative Overrides
- **Create**: `POST /api/v1/billing/admin/entitlements/overrides`
- **Revoke**: `DELETE /api/v1/billing/admin/entitlements/overrides/{overrideId}`
- **List for Account**: `GET /api/v1/billing/admin/entitlements/accounts/{accountId}/overrides`

### 2.5 Evaluation Audit Log Query
- **Endpoint**: `GET /api/v1/billing/admin/entitlements/evaluations/audit`
- **Query Parameters**:
  - `billingAccountId` (optional)
- **Response**: `ApiResponse<List<EntitlementEvaluationAuditEntity>>`
