# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Architecture Readiness REST API Specification — Module 01

**Document ID:** API-SPEC-READINESS-001  
**Base Path:** `/api/v1/admin/resume-intelligence` (also aliased to `/api/admin/resume-intelligence`)  
**Authorization:** Enforces Spring Security `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`  
**Status:** IMPLEMENTED AND TESTED  
**Date:** 2026-11-05  

---

### 1. Endpoint Summary

| HTTP Method | Path | Summary | Success Status | Authorization |
|:---|:---|:---|:---:|:---|
| `GET` | `/readiness` | Retrieves aggregate architecture readiness summary and KPIs | `200 OK` | `ADMIN`, `SUPER_ADMIN` |
| `GET` | `/components` | Retrieves full inventory of verified existing components and gaps | `200 OK` | `ADMIN`, `SUPER_ADMIN` |
| `GET` | `/modules` | Retrieves all 25 modules with dependencies, implementation, and readiness states | `200 OK` | `ADMIN`, `SUPER_ADMIN` |
| `GET` | `/risks` | Retrieves prioritized integration risks, affected modules, and mitigations | `200 OK` | `ADMIN`, `SUPER_ADMIN` |
| `GET` | `/diagnostics` | Retrieves safe operational diagnostics (JVM heap, DB latency, storage, security posture) | `200 OK` | `ADMIN`, `SUPER_ADMIN` |
| `POST` | `/verify` | Triggers an on-demand architecture readiness verification sweep | `200 OK` | `ADMIN`, `SUPER_ADMIN` |

---

### 2. Request and Response Schemas

#### 2.1 GET `/readiness`
**Response Payload:**
```json
{
  "success": true,
  "message": "Architecture readiness summary retrieved successfully",
  "data": {
    "overallStatus": "ACTION_REQUIRED",
    "verifiedExistingCount": 3,
    "partiallyImplementedCount": 4,
    "missingCount": 3,
    "blockedCount": 0,
    "totalComponents": 10,
    "totalModules": 25,
    "completedModules": 1,
    "readyModules": 1,
    "blockedModules": 23,
    "totalRisks": 7,
    "criticalRisks": 1,
    "highRisks": 4,
    "lastVerificationTimestamp": "2026-11-05T21:10:38.007",
    "environment": "Java 21 / Spring Boot 4.1.1 Modular Monolith",
    "activeProfile": "test",
    "deterministicEngineConstrained": true
  },
  "timestamp": "2026-11-05T21:10:38.010"
}
```

#### 2.2 GET `/components`
**Sample Item:**
```json
{
  "id": "CAP-01",
  "componentName": "CandidateResumeServiceImpl",
  "category": "INGESTION_AND_STORAGE",
  "status": "VERIFIED_EXISTING",
  "filePath": "src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java",
  "responsibility": "Handles multipart resume upload, 10MB limit enforcement, %PDF and PK magic-byte validation, malware scanning...",
  "dependencies": ["UserDocumentRepository", "ProfileDocumentStorageService", "TransactionalOutboxService"],
  "publicInterfaces": ["uploadResume", "downloadResume", "previewResume"],
  "databaseDependencies": ["user_documents"],
  "securityRequirements": "Candidate ownership authorization, recruiter application authorization",
  "verificationEvidence": "20/20 unit and security tests passing in Module47DocumentStorageAndResumeSecurityTest."
}
```

#### 2.3 POST `/verify`
**Response Payload:**
```json
{
  "success": true,
  "message": "Architecture readiness verification completed",
  "data": {
    "verificationId": "VERIF-A1B2C3D4",
    "timestamp": "2026-11-05T21:10:38.007",
    "summary": { ... },
    "components": [ ... ],
    "modules": [ ... ],
    "risks": [ ... ],
    "diagnostics": { ... }
  },
  "timestamp": "2026-11-05T21:10:38.015"
}
```

---

### 3. Error Handling and Security Codes

* `401 Unauthorized`: Returned when the JWT token is missing, expired, or invalid.
* `403 Forbidden`: Returned when the authenticated user does not possess `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`.
* Internal stack traces, secrets, database credentials, and storage root paths are strictly masked in all responses.

