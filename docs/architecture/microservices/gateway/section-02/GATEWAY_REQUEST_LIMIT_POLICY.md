# Gateway Request & Resource Limit Policy

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal Security Architect & API Gateway Engineer  
**Status:** ACTIVE  
**Enforcement Boundary:** `hyrrapp-gateway` (`GatewayDispatcherController`, `GatewayPolicyResolver`)

---

## 1. Overview & Resource Protection Principles

The edge gateway enforces strict bounds on inbound HTTP request size, header sizes, and URI lengths to prevent buffer overflow attacks, high-memory JSON deserialization vulnerabilities, and memory exhaustion.

Limits are applied at the perimeter before downstream forwarding and before reading unvalidated streams into server memory.

---

## 2. Resource Limit Profiles & Configuration

Configured under `hyrrapp.gateway.limits.*`:

| Limit Profile | Max Body Size | Primary Target Routes | Rationale & Workflows |
|---|---|---|---|
| **`AUTH`** | 64 KB (65,536 bytes) | `/api/auth/**`, `/actuator/**` | Login credentials, token refreshes, and health probes require tiny JSON bodies (< 4 KB). Bounding to 64 KB completely stops large credential-stuffing dictionary payloads. |
| **`STANDARD`** | 1 MB (1,048,576 bytes) | Standard CRUD (`/api/users/**`, `/api/billing/**`, `/api/notifications/**`) | Accommodates standard user profiles, notifications, and search filters while blocking abusive payloads. |
| **`FORM`** | 5 MB (5,242,880 bytes) | `/api/jobs/**`, `/api/v1/jobs/**`, `/api/applications/**`, `/api/v1/applications/**` | **Dynamic Job Form Engine Compatibility:** Multi-page dynamic form definitions, validation rules, question catalogs, and candidate answers can reach 1–3 MB. A 5 MB cap guarantees legitimate candidate applications succeed. |
| **`UPLOAD`** | 10 MB (10,485,760 bytes) | `/api/profile/**`, `/api/company/**`, `/api/company-verification/**`, `/api/resumes/**`, `/api/documents/**` | Supports PDF/DOCX resumes, company branding logos/banners, and legal business verification certificates. |

---

## 3. Header & URI Length Limits

- **Maximum Header Size:** 16 KB (16,384 bytes). Requests with total header size exceeding 16 KB are rejected with **HTTP 431 Request Header Fields Too Large** (`HEADERS_TOO_LARGE`).
- **Maximum URI Length:** 2,048 characters. Requests exceeding 2,048 characters are rejected with **HTTP 414 URI Too Long** (`URI_TOO_LONG`).

---

## 4. Early Rejection & Content-Length Verification

The gateway performs a two-phase check:
1. **Header Check (Zero-Buffer Rejection):** If an incoming request declares a `Content-Length` header exceeding the route's maximum limit, the request is rejected immediately with HTTP 413 without reading the body.
2. **Actual Body Check:** If the body byte stream exceeds the configured limit (regardless of whether `Content-Length` was declared or manipulated), it is rejected with HTTP 413.

### Standard HTTP 413 Error Response
```http
HTTP/1.1 413 Payload Too Large
Content-Type: application/json

{
  "timestamp": "2026-10-24T14:27:41.040Z",
  "status": 413,
  "error": "Payload Too Large",
  "code": "PAYLOAD_TOO_LARGE",
  "message": "Request payload exceeds allowed limit of 65536 bytes for route: auth",
  "path": "/api/auth/login",
  "correlationId": "req_8b9a2c3d-..."
}
```
