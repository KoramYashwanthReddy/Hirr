# HirrApp Module 27 — Feature Domain Model & Configuration Schema

## 1. Domain Entities & Metadata Model

The Feature Catalog is persisted in PostgreSQL table `billing_feature_catalog` and mapped via `FeatureCatalogEntryEntity`.

```
FeatureCatalogEntryEntity
├── id: Long (Primary Key, Identity)
├── featureKey: String (Unique, e.g., APPLICATION_PIPELINE)
├── displayName: String (Human-readable label)
├── description: String (Detailed functional specification)
├── category: FeatureCategory (Enum: APPLICATION_MANAGEMENT, SCREENING, INTERVIEWS, ...)
├── classification: FeatureClassification (Enum: CORE, SUBSCRIPTION_CONTROLLED, MANDATORY_PLATFORM)
├── entitlementType: EntitlementType (Enum: BOOLEAN, NUMERIC_LIMIT, ENUMERATED, STRUCTURED_CONFIG)
├── audience: FeatureAudience (Enum: COMPANY, INDIVIDUAL_USER, ALL)
├── isMandatory: Boolean (Immutable platform baseline flag)
├── configSchemaJson: Text (JSON Schema defining allowed values)
├── defaultConfigJson: Text (JSON baseline configuration)
├── supportedPlansJson: Text (JSON array of allowed plan codes)
├── dependenciesJson: Text (JSON array of required prerequisite feature keys)
├── incompatibilitiesJson: Text (JSON array of mutually exclusive feature keys)
├── usageMetricKey: String (Associated metric for metering, e.g., candidate.interviews.scheduled)
├── usageMetricUnit: String (Unit label, e.g., interviews, messages)
├── schemaVersion: Integer (Version counter for configuration schema migrations)
├── status: FeatureStatus (Enum: ACTIVE, DEPRECATED, DISABLED)
├── createdAt: LocalDateTime
└── updatedAt: LocalDateTime
```

---

## 2. Canonical Recruitment Feature Matrix

The eight canonical recruitment features and their metadata specifications:

| Feature Key | Category | Entitlement Type | Classification | Mandatory | Dependencies | Incompatibilities | Default Config |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `APPLICATION_PIPELINE` | `APPLICATION_MANAGEMENT` | `BOOLEAN` | `CORE` | **Yes** | `[]` | `[]` | `{"enabled":true}` |
| `ADVANCED_SCREENING` | `SCREENING` | `BOOLEAN` | `SUBSCRIPTION_CONTROLLED` | No | `["APPLICATION_PIPELINE"]` | `[]` | `{"enabled":false}` |
| `INTERVIEW_SCHEDULING` | `INTERVIEWS` | `NUMERIC_LIMIT` | `SUBSCRIPTION_CONTROLLED` | No | `["APPLICATION_PIPELINE"]` | `[]` | `{"limit":50,"isUnlimited":false}` |
| `INTERVIEW_EVALUATION_SCORECARDS` | `EVALUATIONS` | `BOOLEAN` | `SUBSCRIPTION_CONTROLLED` | No | `["INTERVIEW_SCHEDULING"]` | `[]` | `{"enabled":false}` |
| `HIRING_DECISION_WORKFLOW` | `HIRING_DECISION` | `BOOLEAN` | `SUBSCRIPTION_CONTROLLED` | No | `["INTERVIEW_EVALUATION_SCORECARDS"]` | `[]` | `{"enabled":false}` |
| `OFFER_MANAGEMENT` | `OFFERS` | `BOOLEAN` | `SUBSCRIPTION_CONTROLLED` | No | `["HIRING_DECISION_WORKFLOW"]` | `[]` | `{"enabled":false}` |
| `CANDIDATE_RECRUITER_MESSAGING` | `COMMUNICATIONS` | `NUMERIC_LIMIT` | `SUBSCRIPTION_CONTROLLED` | No | `["APPLICATION_PIPELINE"]` | `["LEGACY_MESSAGING"]` | `{"limit":100,"isUnlimited":false}` |
| `RECRUITMENT_ANALYTICS` | `RECRUITMENT_ANALYTICS` | `STRUCTURED_CONFIG` | `SUBSCRIPTION_CONTROLLED` | No | `["APPLICATION_PIPELINE"]` | `[]` | `{"dashboardLevel":"advanced"}` |

---

## 3. Configuration Validation Schemas

Each feature defines a strict JSON Schema adhering to Draft-07 syntax stored in `config_schema_json`.

### 3.1 Numeric Limit Schema (e.g., `INTERVIEW_SCHEDULING`)
```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "type": "object",
  "properties": {
    "limit": {
      "type": "integer",
      "minimum": 0,
      "maximum": 100000
    },
    "isUnlimited": {
      "type": "boolean"
    }
  },
  "required": ["limit", "isUnlimited"],
  "additionalProperties": false
}
```

### 3.2 Structured Configuration Schema (e.g., `RECRUITMENT_ANALYTICS`)
```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "type": "object",
  "properties": {
    "dashboardLevel": {
      "type": "string",
      "enum": ["basic", "standard", "advanced", "executive"]
    },
    "exportFormats": {
      "type": "array",
      "items": {
        "type": "string",
        "enum": ["CSV", "XLSX", "PDF"]
      }
    },
    "scheduledDelivery": {
      "type": "boolean"
    }
  },
  "required": ["dashboardLevel"],
  "additionalProperties": false
}
```

Validation occurs in `SubscriptionFeatureCatalogServiceImpl.validateFeatureConfiguration` before plan assignment or capability persistence.

