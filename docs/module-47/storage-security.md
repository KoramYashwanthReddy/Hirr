# Module 47 — Storage Security & Access Control Specifications

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Security Standard:** Enterprise Defense-in-Depth & Zero-Trust File Access  

---

## 1. Storage Isolation Principles

### 1.1 Private by Default
- Document contents are stored strictly outside the web server root.
- The default filesystem directory `data/documents/` is never directly mapped to an HTTP route or web server document root.
- Storage objects cannot be accessed via direct path URLs, directory browsing, or public cloud URLs.
- Every read, download, or preview operation requires authentication and authorization via Spring Security filters.

### 1.2 Path Traversal & Injection Defense
- Storage references and filenames are strictly sanitized before interaction with the filesystem.
- Filename validation rejects:
  - Relative navigation sequences (`..`, `/`, `\`).
  - Null bytes (`\0`).
  - Control characters or shell meta-characters.
- Filesystem path resolution computes:
  ```java
  Path resolved = basePath.resolve(normalizedRef).normalize();
  if (!resolved.startsWith(basePath)) {
      throw new SecurityException("Path traversal prohibited: " + storageReference);
  }
  ```

---

## 2. Insecure Direct Object Reference (IDOR) Protection

### 2.1 Candidate Document Boundary
- Endpoints under `/api/v1/candidates/me/resumes/**` resolve the requesting user from the authenticated `UserPrincipal`.
- Queries strictly enforce `user_id == principal.id`:
  ```java
  UserDocument doc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeId, user.getId())
      .orElseThrow(() -> new ResourceNotFoundException("Active resume not found with ID: " + resumeId));
  ```
- Any attempt by Candidate A to access Candidate B's document ID results in `403 Forbidden` (`AccessDeniedException`) or `404 Not Found`.

### 2.2 Recruiter & Application Access Boundary
- Recruiters do **not** have blanket access to a candidate's personal resume repository.
- A recruiter with `ROLE_RECRUITER` or `ROLE_HIRING_MANAGER` can access a resume **only** through the application endpoint:
  `/api/v1/candidates/applications/{applicationId}/resumes/{resumeId}/download`
  `/api/v1/candidates/applications/{applicationId}/resumes/{resumeId}/preview`
- The application service verifies:
  1. The application exists.
  2. The recruiter belongs to the hiring company associated with the job application or holds `ROLE_ADMIN` / `ROLE_SUPER_ADMIN`.
  3. `application.getResumeDocumentId().equals(resumeId)` — confirming the requested document is the exact one submitted with the application.

---

## 3. Inline Preview Security Headers

To prevent Cross-Site Scripting (XSS), MIME confusion, and clickjacking attacks when viewing PDF resumes directly inside browsers, all preview responses enforce:

| Header | Value | Purpose |
| :--- | :--- | :--- |
| `Content-Disposition` | `inline; filename="<sanitized>.pdf"` | Instructs browser to render inline safely while identifying safe filename. |
| `Content-Type` | `application/pdf` | Explicitly declared content type matching verified file contents. |
| `X-Content-Type-Options` | `nosniff` | Disables browser MIME-type sniffing, preventing executable content execution. |
| `Content-Security-Policy` | `default-src 'none'; frame-ancestors 'none'; sandbox` | Disables script execution, embeds, plugins, and frame rendering. |
| `Cache-Control` | `private, no-cache, no-store, must-revalidate` | Prevents intermediate proxies or shared browser caches from storing private documents. |
| `X-Frame-Options` | `DENY` | Prevents malicious sites from embedding documents in hidden iframes (clickjacking). |

---

## 4. Malware Scanning & Fail-Closed Quarantine Policy

- All uploaded files are inspected by `EnterpriseMalwareScanner` before persistence:
  - **EICAR Standard Antivirus Test Signatures:** Detected and flagged immediately.
  - **Windows PE Executables (MZ Header `0x4D 0x5A`):** Masquerading as PDF/Word is detected and rejected.
  - **Linux ELF Executables (`0x7F 0x45 0x4C 0x46`):** Detected and blocked.
  - **Embedded Script Tags & Shell Patterns:** `<script`, `wscript.shell`, and `powershell` invocation payloads are blocked.
- **Fail-Closed Access Control:** If a document is flagged with status `INFECTED` or `QUARANTINED`, `downloadResume`, `previewResume`, and recruiter access endpoints immediately throw `AccessDeniedException`:
  ```java
  if ("INFECTED".equalsIgnoreCase(doc.getScanStatus()) || "QUARANTINED".equalsIgnoreCase(doc.getScanStatus())) {
      throw new AccessDeniedException("This document is quarantined due to detected security risks and cannot be accessed.");
  }
  ```
