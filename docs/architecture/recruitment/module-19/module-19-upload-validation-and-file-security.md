# Module 19 — Upload Validation & File Security Report

## 1. Scope & Objective

This report details the server-side file inspection, magic-byte signature validation, filename sanitization, and attack-mitigation mechanisms implemented in Module 19.

---

## 2. Validation Pipeline

```mermaid
flowchart TD
    Upload["MultipartFile Upload Request"] --> S1["1. File Size Check (<= 10MB)"]
    S1 --> S2["2. Non-Empty Validation"]
    S2 --> S3["3. Filename Safety Check<br/>(Length <= 255, Null Byte \0, Path Traversal ../)"]
    S3 --> S4["4. Extension Allowlist Check<br/>(.pdf, .docx, .doc, .png, .jpg, .jpeg)"]
    S4 --> S5["5. Executable / Script Inspection<br/>(Reject MZ Header, <script>, <html>, <!doctype>)"]
    S5 --> S6["6. Magic-Byte Signature Verification"]
    S6 --> S7["7. SHA-256 Checksum Calculation"]
    S7 --> Valid["Validated File Payload"]
```

---

## 3. Signature & Magic-Byte Allowlist

HirrApp enforces strict magic-byte matching to prevent malicious file renaming (such as renaming an `.exe` or `.sh` script to `.pdf`):

| File Extension | Expected MIME Type | Magic Bytes / Header Signature | Hex Representation |
| :--- | :--- | :--- | :--- |
| `.pdf` | `application/pdf` | `%PDF-` | `0x25 0x50 0x44 0x46` |
| `.png` | `image/png` | `\x89PNG` | `0x89 0x50 0x4E 0x47` |
| `.jpg` / `.jpeg` | `image/jpeg` | JPEG SOI | `0xFF 0xD8 0xFF` |
| `.docx` | `application/vnd.openxmlformats...` | PK Zip Header | `0x50 0x4B 0x03 0x04` |

---

## 4. Attack Mitigations

1. **Path Traversal Attacks**:
   - Filenames containing `..`, `/`, `\`, or null bytes `\0` are rejected immediately with `BadRequestException`.
   - On disk, filenames are normalized using regular expressions `[^a-zA-Z0-9._-]` $\to$ `_`.
   - Physical storage paths are generated using UUID tokens and verified with `resolved.startsWith(basePath)`.
2. **XSS & Content Sniffing**:
   - Active HTML constructs (`<script`, `<html`, `<!doctype`) are scanned in the file header and rejected.
   - All download and preview responses enforce `X-Content-Type-Options: nosniff`.
   - Previews enforce `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; sandbox` and `X-Frame-Options: DENY`.
3. **Denial of Service (DoS)**:
   - Request size capped at 10MB at the application gateway and controller filter level.

