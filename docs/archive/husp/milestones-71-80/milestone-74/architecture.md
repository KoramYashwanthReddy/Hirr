# Architecture Specification — HUSP Module 74

## 1. System Architecture Overview

Module 74 provides secure, reliable search result export and report management for authorized recruiters and hiring teams.

```mermaid
flowchart TD
    User["Authenticated User / Recruiter"] -->|POST /api/v1/search/exports| Controller["SearchExportController"]
    Controller -->|Submit Job| Service["SearchExportService"]
    
    Service -->|Authorization & Field Masking| PermEngine["Field-Level Permission Filter"]
    Service -->|Audit Request| AuditRepo["SearchExportAuditRecordRepository"]
    
    Service -->|Fetch Records| SearchOrch["CandidateSearchService / SavedSearchService / SearchTemplateService"]
    Service -->|Generate File| DocGen["SearchExportDocumentGenerator (CSV/XLSX/PDF)"]
    Service -->|Private Storage| Storage["SearchExportStorageService (data/reports)"]
    
    Storage -->|Atomic Temp Write & Move| Disk["Private Local File Storage"]
    Service -->|Persist Metadata| DB["SearchReportRepository / PostgreSQL"]
    Service -->|Notify User| Notif["NotificationService"]
    
    User -->|GET /api/v1/search/reports/{id}/download| ReportCtrl["SearchReportController"]
    ReportCtrl -->|Ownership & Expiry Check| Service
    Service -->|Stream Content| User
```

---

## 2. Component Design

1. **`SearchExportJob`**:
   - Represents the stateful asynchronous export processing job.
   - Manages bounded batch processing and progress tracking.
2. **`SearchReport`**:
   - Represents the landed, immutable report metadata.
   - Maintains record counts, file size in bytes, SHA-256 hash, download telemetry, and expiration date (default 30 days).
3. **`SearchExportStorageService`**:
   - Private file storage abstraction isolating report files from public web assets.
   - Computes SHA-256 integrity hashes and prevents path traversal attacks.
4. **`SearchExportDocumentGenerator`**:
   - Pure Java document generator producing RFC 4180 CSV, SpreadsheetML XLSX, and PDF-1.4 documents without formula injection risks.

