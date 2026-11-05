# Recruitment Document Security & Storage Isolation

## 1. Document Inventory
HirrApp stores critical recruitment documents:
- Candidate resumes and CVs (`PDF`, `DOCX`).
- Interview evaluation attachments and coding challenge artifacts.
- Official offer letters (`PDF`).
- Pre-hire verification proofs: government IDs, background check releases, degree certificates.

---

## 2. Storage Security & Presigned URLs

### 2.1 Storage Key Partitioning
Document storage keys in Cloud Storage / S3 are strictly partitioned:
```
recruitment/{companyId}/applications/{applicationId}/{documentType}/{randomUUID}.pdf
```
No document key can be accessed or discovered without knowing the tenant isolation key.

### 2.2 Time-Limited Presigned URLs
- Direct document bytes are not served through long-lived public URLs.
- The backend generates short-lived presigned download URLs (TTL: 15 minutes) only after authenticating the caller's role and tenant ownership.

### 2.3 Upload Validation
- File content validation checks magic bytes (file signature) rather than relying on client-supplied `Content-Type`.
- File size is strictly enforced (maximum 10MB per resume, 25MB per pre-hire bundle).\n