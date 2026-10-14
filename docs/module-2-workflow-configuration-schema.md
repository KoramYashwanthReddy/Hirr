# Module 2 — Workflow Configuration Schema

## 1. Overview
The workflow configuration system allows authorized Administrators to define, sequence, validate, and version multi-stage verification workflows without modifying frontend code or redeploying the application.

## 2. Entity Hierarchy

```
VerificationWorkflowDefinition (Code, Name, Description, IsActive)
       │
       └── 1 : N ── VerificationWorkflowVersion (VersionNumber, Status: DRAFT/PUBLISHED/DEPRECATED, IsCurrentActive)
                           │
                           └── 1 : N ── VerificationWorkflowStageDefinition (StageKey, StageName, Type, Order, Mandatory, Applicability, Prerequisites)
```

## 3. JSON Configuration Schema (REST DTO)

### 3.1. Stage Definition Schema (`WorkflowStageDefinitionDto`)
```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "title": "WorkflowStageDefinitionDto",
  "type": "object",
  "required": ["stageKey", "stageName", "stageType", "displayOrder"],
  "properties": {
    "id": { "type": ["integer", "null"] },
    "stageKey": {
      "type": "string",
      "pattern": "^[A-Z0-9_]{3,60}$",
      "description": "Unique key identifier for the stage within the workflow version"
    },
    "stageName": {
      "type": "string",
      "minLength": 3,
      "maxLength": 120
    },
    "stageType": {
      "type": "string",
      "enum": [
        "COMPANY_IDENTITY",
        "BUSINESS_REGISTRATION",
        "TAX_IDENTIFICATION",
        "AUTHORIZED_REPRESENTATIVE",
        "BUSINESS_ADDRESS",
        "HIRR_TEAM_REVIEW",
        "DECISION_ACTIVATION"
      ]
    },
    "displayOrder": {
      "type": "integer",
      "minimum": 1,
      "maximum": 50
    },
    "description": { "type": "string" },
    "isMandatory": { "type": "boolean", "default": true },
    "applicabilityCondition": {
      "type": "string",
      "enum": ["DEFAULT", "ALWAYS", "GST_REGISTERED", "JURISDICTION_INDIA", "COMPANY_TYPE_PVT_LTD"],
      "description": "Safe, non-executable policy rule key"
    },
    "prerequisiteStageKeys": {
      "type": "array",
      "items": { "type": "string" },
      "description": "List of stage keys that must complete before this stage unlocks"
    },
    "requiredFields": {
      "type": "array",
      "items": { "type": "string" },
      "description": "Form fields required in stageData payload"
    },
    "requiredEvidenceTypes": {
      "type": "array",
      "items": { "type": "string" },
      "description": "Document evidence types required"
    }
  }
}
```

### 3.2. Version Configuration Schema (`WorkflowConfigurationDto`)
```json
{
  "id": 1,
  "code": "STANDARD_COMPANY_VERIFICATION",
  "name": "Standard Company Verification Workflow",
  "description": "Authoritative multi-stage verification workflow for enterprise employers.",
  "versionId": 1,
  "versionNumber": 1,
  "status": "PUBLISHED",
  "isCurrentActive": true,
  "publishedAt": "2026-10-14T08:00:00Z",
  "publishedBy": "system",
  "changeSummary": "Initial baseline enterprise verification workflow with 7 sequential stages.",
  "stages": [ ... ]
}
```

## 4. Safe Non-Executable Rule Evaluation
To prevent Remote Code Execution (RCE) and injection vulnerabilities, arbitrary administrator scripts are never executed. Applicability rules are strictly mapped to deterministic runtime evaluation logic in [VerificationWorkflowConfigServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/VerificationWorkflowConfigServiceImpl.java#L220-L240):
- `ALWAYS`: Unconditionally true.
- `GST_REGISTERED`: Evaluates against company `taxRegistrationType == GST_REGISTERED`.
- `JURISDICTION_INDIA`: Evaluates against `companyJurisdiction == INDIA`.
- `COMPANY_TYPE_PVT_LTD`: Evaluates against `companyType in [PRIVATE_LIMITED, PUBLIC_LIMITED]`.
- `DEFAULT`: Evaluates to true unless specific policy exemptions apply.
