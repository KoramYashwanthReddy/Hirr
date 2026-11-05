# HirrApp Module 27 — Entitlement API Contracts & Specifications

## 1. Public Entitlement Evaluation Contract (`GET /api/v1/entitlements/evaluate`)

### Request
* **Endpoint:** `GET /api/v1/entitlements/evaluate?companyId={companyId}`
* **Headers:** `Authorization: Bearer <JWT>`
* **Authorization:** Tenant scoped. Authenticated user must belong to `companyId` (as `COMPANY_ADMIN` or `RECRUITER`) or hold `ROLE_SUPER_ADMIN`. Cross-tenant requests return `403 Forbidden`.

### Response Payload (`RecruitmentEntitlementEvaluationContractDto`)
```json
{
  "companyId": 500,
  "planId": "PRO",
  "planVersion": 2,
  "catalogVersion": 1,
  "subscriptionStatus": "ACTIVE",
  "isEntitled": true,
  "entitlements": {
    "APPLICATION_PIPELINE": {
      "enabled": true,
      "type": "BOOLEAN"
    },
    "ADVANCED_SCREENING": {
      "enabled": true,
      "type": "BOOLEAN"
    },
    "INTERVIEW_SCHEDULING": {
      "enabled": true,
      "type": "NUMERIC_LIMIT",
      "numericLimit": 50,
      "isUnlimited": false
    },
    "INTERVIEW_EVALUATION_SCORECARDS": {
      "enabled": true,
      "type": "BOOLEAN"
    },
    "HIRING_DECISION_WORKFLOW": {
      "enabled": true,
      "type": "BOOLEAN"
    },
    "OFFER_MANAGEMENT": {
      "enabled": false,
      "type": "BOOLEAN"
    },
    "CANDIDATE_RECRUITER_MESSAGING": {
      "enabled": true,
      "type": "NUMERIC_LIMIT",
      "numericLimit": 500,
      "isUnlimited": true
    },
    "RECRUITMENT_ANALYTICS": {
      "enabled": true,
      "type": "STRUCTURED_CONFIG",
      "configJson": "{\"dashboardLevel\":\"advanced\",\"exportFormats\":[\"CSV\",\"PDF\"]}"
    }
  },
  "evaluatedAt": "2026-10-31T15:30:00.000Z"
}
```

---

## 2. Internal Service-to-Service Contract (`GET /internal/v1/entitlements/evaluate/{companyId}`)

* **Endpoint:** `GET /internal/v1/entitlements/evaluate/{companyId}`
* **Headers:** `X-Internal-Service: hirr-gateway`, `X-Correlation-ID: <UUID>`
* **Purpose:** High-throughput, internal-only endpoint for API Gateway, Module 28 Enforcement Filters, and microservice mesh routing. Bypasses user tenant session parsing, validated via mutual TLS / internal VPC token.
* **Payload:** Identical to Section 1.

---

## 3. Administrative Catalog & Dependency API Contracts

### 3.1 Validate Draft Feature Selection
* **Endpoint:** `POST /api/v1/superadmin/subscription/catalog/validate-dependencies`
* **Request:** JSON array of selected feature keys: `["APPLICATION_PIPELINE", "OFFER_MANAGEMENT"]`
* **Response:**
```json
{
  "valid": false,
  "errors": [
    "Feature 'OFFER_MANAGEMENT' requires missing dependency 'HIRING_DECISION_WORKFLOW'."
  ],
  "warnings": [],
  "missingDependencies": ["HIRING_DECISION_WORKFLOW"],
  "incompatibleFeatures": [],
  "circularDependencyChains": []
}
```

### 3.2 Resolve Cascading Dependencies
* **Endpoint:** `GET /api/v1/superadmin/subscription/catalog/dependencies/cascading?featureKey=OFFER_MANAGEMENT`
* **Response:**
```json
[
  "HIRING_DECISION_WORKFLOW",
  "INTERVIEW_EVALUATION_SCORECARDS",
  "INTERVIEW_SCHEDULING",
  "APPLICATION_PIPELINE"
]
```

### 3.3 Resolve Impacted Dependents
* **Endpoint:** `GET /api/v1/superadmin/subscription/catalog/dependencies/dependents?featureKey=INTERVIEW_SCHEDULING`
* **Response:**
```json
[
  "INTERVIEW_EVALUATION_SCORECARDS",
  "HIRING_DECISION_WORKFLOW",
  "OFFER_MANAGEMENT"
]
```

