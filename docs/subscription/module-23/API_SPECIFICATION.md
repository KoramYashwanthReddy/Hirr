# Module 23: REST API Specification

## 1. Customer Endpoints
Base URL: `/api/v1/billing/customer/invoices`
Authentication: Bearer JWT (`ROLE_USER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`)

### 1.1 Download Authorized Invoice PDF
- **Endpoint**: `GET /{id}/download`
- **Description**: Streams the raw binary PDF file for the specified invoice.
- **Headers**:
  - Response `Content-Type`: `application/pdf`
  - Response `Content-Disposition`: `attachment; filename="Invoice-INV-202610-00043.pdf"`
- **Status Codes**:
  - `200 OK`: Binary stream
  - `401 Unauthorized`: Not authenticated
  - `403 Forbidden`: IDOR prevention; user does not own invoice
  - `404 Not Found`: Invoice or document not found

### 1.2 Get Invoice Document Metadata
- **Endpoint**: `GET /{id}/document`
- **Description**: Retrieves current PDF document generation and storage status.
- **Response**:
```json
{
  "id": 12,
  "invoiceId": 43,
  "invoiceNumber": "INV-202610-00043",
  "documentVersion": 1,
  "status": "STORED",
  "storageProvider": "LOCAL_FILESYSTEM",
  "storageReference": "invoices/2026/10/INV-202610-00043-v1-a8af901b.pdf",
  "mimeType": "application/pdf",
  "fileSize": 24810,
  "checksumSha256": "31ed3d06f632040c06a90003ba03ce7297a34a445bdcb588a4b9e482e426d0fd",
  "generatedAt": "2026-10-18T05:30:00",
  "templateVersion": "v1.4"
}
```

### 1.3 Get Invoice Delivery Status
- **Endpoint**: `GET /{id}/delivery`
- **Description**: Returns recent delivery status and transmission history.
- **Response**: Array of `InvoiceDeliveryResponseDto`.

### 1.4 Request Invoice Resend
- **Endpoint**: `POST /{id}/resend`
- **Description**: Customer self-service request to resend invoice to billing email.
- **Rate Limit**: Max 3 requests per hour per invoice.
- **Request Body** (optional):
```json
{
  "deliveryChannel": "EMAIL_LINK",
  "reason": "Customer misplaced original email"
}
```
- **Response**: `200 OK` with `InvoiceDeliveryResponseDto`.

---

## 2. Super Admin Endpoints
Base URL: `/api/v1/billing/admin/invoices`
Authentication: Bearer JWT (`ROLE_SUPER_ADMIN`)

### 2.1 Get Document Operations Metrics
- **Endpoint**: `GET /documents/metrics`
- **Description**: Real-time KPI counters for documents and deliveries.
- **Response**:
```json
{
  "totalDocumentsGenerated": 1420,
  "pendingGeneration": 2,
  "generationFailures": 0,
  "storageFailures": 0,
  "totalDeliveries": 1390,
  "sentDeliveries": 1385,
  "pendingRetries": 3,
  "failedDeliveries": 2,
  "integrityMismatches": 0
}
```

### 2.2 Verify Document Cryptographic Integrity
- **Endpoint**: `GET /{id}/verify-integrity`
- **Description**: Recomputes SHA-256 digest on disk and validates against recorded database checksum.
- **Response**:
```json
{
  "invoiceId": 43,
  "invoiceNumber": "INV-202610-00043",
  "documentVersion": 1,
  "status": "VALID",
  "verified": true,
  "expectedHash": "31ed3d06f632040c06a90003ba03ce7297a34a445bdcb588a4b9e482e426d0fd",
  "actualHash": "31ed3d06f632040c06a90003ba03ce7297a34a445bdcb588a4b9e482e426d0fd",
  "message": "Document integrity verified: SHA-256 checksum matches stored file exactly."
}
```

### 2.3 Regenerate Invoice Document
- **Endpoint**: `POST /{id}/regenerate-pdf`
- **Description**: Re-renders PDF strictly from immutable financial snapshot, creates incremented document version, and retires prior versions.
- **Request Body**:
```json
{
  "reason": "Updated company legal trade name layout",
  "templateVersion": "v1.4",
  "forceRegenerate": true
}
```
- **Response**: `200 OK` with updated `InvoiceDocumentResponseDto`.

### 2.4 Retry Failed Storage
- **Endpoint**: `POST /{id}/retry-storage`
- **Description**: Retries persisting generated PDF content for documents in `STORAGE_FAILED` status.

### 2.5 Admin Manual Resend
- **Endpoint**: `POST /{id}/resend`
- **Description**: Administrative resend with recipient override capability and rate-limit exemption.
- **Request Body**:
```json
{
  "recipientEmail": "finance-director@client.com",
  "recipientName": "Finance Director",
  "deliveryChannel": "EMAIL_LINK",
  "reason": "Billing contact updated by customer support"
}
```
