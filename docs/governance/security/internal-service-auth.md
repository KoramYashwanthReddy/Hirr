# Internal Service Authentication & Cryptographic Signatures

## 1. Overview

Direct service-to-service communication is secured via cryptographic **HMAC-SHA256 request signing** using [`InternalHmacSigner`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java).

This mechanism eliminates cleartext credentials in transmission, prevents request tampering, and shields against replay attacks.

---

## 2. Request Signing Flow

```
+-----------------------------------------------------------------------------------+
| 1. Client Microservice (e.g., hyrrapp-billing-service)                            |
|    • Calculates epoch timestamp: timestamp = System.currentTimeMillis()          |
|    • Forms canonical payload: data = "hyrrapp-billing-service:1771746000000:/path"|
|    • Generates HMAC-SHA256 signature using internal shared secret key             |
|    • Injects headers:                                                             |
|        X-Caller-Service: hyrrapp-billing-service                                  |
|        X-Internal-Timestamp: 1771746000000                                        |
|        X-Internal-Signature: e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495...|
+-----------------------------------------------------------------------------------+
                                         │
                                         ▼ (HTTP Request)
+-----------------------------------------------------------------------------------+
| 2. Server Microservice (e.g., hyrrapp-notification-service)                       |
|    • InternalServiceSecurityFilter intercepts request before controller           |
|    • Checks timestamp skew:                                                       |
|        Math.abs(now - timestamp) <= 300,000 ms (5 minutes)                        |
|    • Computes expected HMAC-SHA256 over received data                             |
|    • Compares expected vs received signature using MessageDigest.isEqual          |
|        (Constant-time comparison prevents timing attacks)                         |
|    • If valid -> Proceed into controller chain                                    |
|    • If invalid or expired -> Returns HTTP 403 Forbidden                          |
+-----------------------------------------------------------------------------------+
```

---

## 3. Backward Compatibility

During transitional phases where certain monolithic callers have not yet adopted dynamic signature calculation:
* The filter checks for the pre-shared key header `X-Internal-Service-Key`.
* Validation uses constant-time string byte comparison (`MessageDigest.isEqual`).
* Cleartext keys are scrubbed and never printed to logs or error messages.
