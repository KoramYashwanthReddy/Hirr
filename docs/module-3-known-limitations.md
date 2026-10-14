# Module 3 — Known Limitations

## Scope and Intentional Architectural Boundaries
This document details intentional trade-offs and architectural boundaries in Module 3.

---

## Known Limitations

1. **Document Binary Storage**:
   - Verification entities store secure URI references (`storageReference`) and cryptographic hashes (`checksum`), not the raw binary byte stream. Integration with live AWS S3 or MinIO buckets is managed via the private document storage service rather than raw JPA blob columns.

2. **Database Migration Framework**:
   - The platform uses Spring Boot's SQL initialization with `schema.sql` (using delimiter `^^^`) and `SuperAdminInitializer.java` runtime execution rather than Flyway or Liquibase. This reflects the existing design of the monolith and avoids introducing competing migration engines.

3. **Row-Level Security (PostgreSQL RLS)**:
   - Tenant isolation is currently enforced programmatically at the Spring Security and Spring Data JPA repository layer via mandatory tenant-scoped queries (e.g. `findByVerificationCaseCompanyId`). Native PostgreSQL row-level security policies (`ALTER TABLE ... ENABLE ROW LEVEL SECURITY`) are not enabled by default because connection pooling in HikariCP shares database connections across tenants.

4. **Document Archival & Retention**:
   - Soft-delete flags (`isArchived`, `deletedAt`) are implemented on `verification_documents`. Automated scheduled background jobs for hard purging expired statutory files in accordance with regulatory retention policies belong to subsequent operational compliance modules.
