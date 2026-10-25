# Module 47 — Upload Validation & Content Inspection Architecture

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Standard:** Strict Input Validation & Binary Content Verification  

---

## 1. Multi-Stage Validation Pipeline

Every file submitted to HirrApp's document subsystem passes through an exhaustive multi-stage validation pipeline:

```
[Incoming Request]
       │
       ▼
[Stage 1: Size Restriction Check]
       │ Enforces file.getSize() <= 10,485,760 bytes (10MB)
       ▼
[Stage 2: Storage Quota Verification]
       │ Checks count of active candidate resumes < 10
       ▼
[Stage 3: Filename Sanitization]
       │ Strips path traversal sequences (..), slashes (/ \), and null bytes (\0)
       ▼
[Stage 4: Extension Allowlist Inspection]
       │ Restricts extension strictly to [.pdf, .docx]
       ▼
[Stage 5: Magic-Byte Header Verification]
       │ PDF: Must start with %PDF (0x25 0x50 0x44 0x46)
       │ DOCX: Must start with PK ZIP header (0x50 0x4B)
       ▼
[Stage 6: Inline Malware & Exploit Scan]
       │ Scans for EICAR, MZ/PE binaries, ELF binaries, and active scripts
       ▼
[Stage 7: Cryptographic Checksum Computation]
       │ Generates SHA-256 hash across raw file bytes
       ▼
[Stage 8: Atomic Persistence & Transactional Outbox Event]
```

---

## 2. Magic-Byte Validation Specification

Browser-provided MIME types (e.g. `multipart.getContentType()`) and client-side file extensions are trivial to spoof. An attacker can rename an executable (`malware.exe`) to `resume.pdf` to bypass naive extension filters.

HirrApp inspects the initial byte array headers:

### 2.1 PDF Verification
```java
if (extension.equals(".pdf")) {
    if (bytes.length < 4 || 
        bytes[0] != 0x25 || // '%'
        bytes[1] != 0x50 || // 'P'
        bytes[2] != 0x44 || // 'D'
        bytes[3] != 0x46) { // 'F'
        throw new BadRequestException("File content does not match genuine PDF magic-byte header (%PDF)");
    }
}
```

### 2.2 Word (DOCX) Verification
Microsoft Word `.docx` documents are Open Packaging Conventions (OPC) ZIP archives. Genuine documents start with the PK header:
```java
if (extension.equals(".docx")) {
    if (bytes.length < 4 || 
        bytes[0] != 0x50 || // 'P'
        bytes[1] != 0x4B) { // 'K'
        throw new BadRequestException("File content does not match genuine DOCX document format (PK header)");
    }
}
```

---

## 3. Cryptographic Integrity: SHA-256

Every stored file computes an immutable SHA-256 checksum at the point of ingestion:
```java
MessageDigest md = MessageDigest.getInstance("SHA-256");
String checksum = HexFormat.of().formatHex(md.digest(bytes));
```
The resulting 64-character hexadecimal digest is persisted to `user_documents.file_checksum`. This allows:
- Bit-level verification that stored files have not suffered silent corruption.
- Audit verification that a recruiter reviewed the exact bitstream submitted by the applicant.
- Rapid deduplication analysis without reading full disk contents.
