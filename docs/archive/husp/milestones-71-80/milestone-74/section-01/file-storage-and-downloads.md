# Secure File Storage and Downloads — HUSP Module 74

## 1. Storage Architecture

1. **Storage Isolation**:
   - Files are stored in a private directory configured by `hyrrapp.search.export.storage-dir` (default: `data/reports`).
   - The directory is outside the servlet static asset path (`/static/**`, `/app/**`), preventing unauthenticated direct HTTP downloads.
2. **Directory Partitioning**:
   - Organized by date and unique report identifiers: `data/reports/YYYY/MM/{reportId}-{uuid}.{ext}`.
3. **Atomic Writing**:
   - Files are initially written to `.tmp` files in the destination directory and moved via atomic rename (`StandardCopyOption.ATOMIC_MOVE`) to avoid partial reads by download threads.
4. **Path Traversal Protection**:
   - Paths are strictly resolved and normalized using `basePath.resolve(normalizedRef).normalize()`. Any reference containing `..` or leading slashes that attempts to escape `basePath` raises an immediate `SecurityException`.
5. **Integrity Validation**:
   - Every file's SHA-256 hash is computed upon writing and verified during download checks.

---

## 2. Protected Download Workflow

1. Requester is authenticated via JWT `UserPrincipal`.
2. Report ownership (`report.userId == principal.id`) or tenant match is verified.
3. Report is validated to not be deleted (`deletedAt == null`) and not expired (`isExpired() == false`).
4. Download counter is incremented and `lastDownloadedAt` updated.
5. Content is streamed with security headers:
   - `Content-Disposition: attachment; filename="report-..."`
   - `Content-Type: text/csv` / `application/pdf` / `application/vnd.openxmlformats-...`
   - `X-Content-Type-Options: nosniff`
6. Audit event `REPORT_DOWNLOADED` is logged.

