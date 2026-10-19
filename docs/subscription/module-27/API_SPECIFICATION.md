# MODULE 27: FEATURE FLAGS & PLAN CAPABILITY REGISTRY — API SPECIFICATION

## 1. Overview
Module 27 exposes Super Admin endpoints for managing plan-version capabilities, feature dependencies, and emergency kill switches, along with customer runtime availability endpoints.

Base Paths:
* Super Admin: `/api/v1/billing/admin/capabilities` (also `/api/super-admin/billing/capabilities`)
* Customer Runtime: `/api/v1/features/runtime`

---

## 2. Super Admin Capabilities Endpoints

### 2.1 Get Plan Version Capabilities
`GET /api/v1/billing/admin/capabilities/plans/{planId}/versions/{versionId}`
* **Authorization**: `SUPER_ADMIN`
* **Response**:
```json
{
  "success": true,
  "message": "Plan capabilities retrieved successfully",
  "data": [
    {
      "id": 1,
      "planId": 10,
      "planVersionId": 101,
      "featureCode": "ADVANCED_ANALYTICS",
      "featureName": "Advanced Recruitment Analytics",
      "valueType": "BOOLEAN",
      "booleanValue": true,
      "numericLimit": -1,
      "isIncluded": true,
      "status": "ACTIVE"
    }
  ]
}
```

### 2.2 Upsert Plan Capability
`POST /api/v1/billing/admin/capabilities/plans/{planId}/versions/{versionId}`
* **Authorization**: `SUPER_ADMIN`
* **Request**:
```json
{
  "featureCode": "AI_MATCHING",
  "featureName": "AI Candidate Match Scoring",
  "valueType": "BOOLEAN",
  "booleanValue": true,
  "isIncluded": true,
  "status": "ACTIVE"
}
```
* **Status**: 200 OK (or 409 Conflict if plan version is `PUBLISHED`)

### 2.3 Delete Plan Capability
`DELETE /api/v1/billing/admin/capabilities/plans/{planId}/versions/{versionId}/{featureCode}`
* **Authorization**: `SUPER_ADMIN`

### 2.4 Clone Capabilities Between Versions
`POST /api/v1/billing/admin/capabilities/plans/{planId}/versions/{targetVersionId}/clone-from/{sourceVersionId}`
* **Authorization**: `SUPER_ADMIN`

### 2.5 Feature Dependencies Management
* `GET /api/v1/billing/admin/capabilities/dependencies?featureCode={code}`
* `POST /api/v1/billing/admin/capabilities/dependencies`
```json
{
  "featureCode": "ADVANCED_ANALYTICS",
  "dependsOnFeatureCode": "JOB_POSTINGS",
  "dependencyType": "REQUIRED"
}
```
* `DELETE /api/v1/billing/admin/capabilities/dependencies/{dependencyId}`

### 2.6 Emergency Kill Switch
`POST /api/v1/billing/admin/capabilities/emergency-disable`
```json
{
  "featureKey": "RESUME_PARSING",
  "reason": "Security vulnerability detected in upstream parser"
}
```

### 2.7 Feature Audit History
`GET /api/v1/billing/admin/capabilities/audit?featureKey={key}&page=0&size=20`

### 2.8 Diagnostic Composite Evaluation
`POST /api/v1/billing/admin/capabilities/evaluate-composite`
```json
{
  "featureKey": "ADVANCED_ANALYTICS",
  "companyId": 10,
  "billingAccountId": 1,
  "currentUsage": 0
}
```

---

## 3. Customer Runtime Availability Endpoints

### 3.1 Runtime Feature Availability
`GET /api/v1/features/runtime/evaluate?featureKey={key}&companyId={cid}&currentUsage={usage}`
`POST /api/v1/features/runtime/evaluate`
* **Authorization**: Authenticated tenant member or platform admin
* **Response**:
```json
{
  "success": true,
  "message": "Feature evaluation complete",
  "data": {
    "featureKey": "ADVANCED_ANALYTICS",
    "featureName": "Advanced Recruitment Analytics",
    "allowed": true,
    "decision": "ALLOWED",
    "denialCategory": "NONE",
    "reasonCode": "ACCESS_GRANTED",
    "message": "Feature access authorized across operational flag, plan capability, subscription, and permissions.",
    "operationalFlagEnabled": true,
    "planCapabilityIncluded": true,
    "subscriptionEntitled": true,
    "userAuthorized": true,
    "effectiveLimit": -1,
    "currentUsage": 0,
    "billingAccountId": 1,
    "companyId": 10
  }
}
```
