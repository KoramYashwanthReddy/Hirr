# Module 29 — Provider Webhook Security and Validation

## 1. Executive Summary

Payment webhooks originate from external networks and represent untrusted ingress vectors until cryptographically authenticated. In Module 29, the webhook security perimeter guarantees:
1. Every incoming webhook payload is validated against cryptographic signatures before any business logic is executed.
2. Ingestion strictly fails closed: missing signatures, unconfigured secrets, forged signatures, or truncated bodies are immediately rejected with HTTP 400.
3. Payloads exceeding strict size thresholds (256 KB) are rejected to eliminate Denial-of-Service (DoS) and memory exhaustion vectors.
4. Timing attacks are mitigated through constant-time byte comparisons.
5. All security rejections, validation failures, and quarantine actions are logged with correlation IDs and audit telemetry.

---

## 2. Threat Model & Countermeasures

| Threat Vector | Attack Mechanism | HirrApp Countermeasure |
|---|---|---|
| **Signature Forgery** | Attacker crafts a synthetic `payment.captured` event to gain free subscription access. | The raw HTTP body is hashed with HMAC-SHA256 using the pre-shared provider secret (`RAZORPAY_WEBHOOK_SECRET`). The computed hash is compared to `X-Razorpay-Signature`. |
| **Timing Attack** | Attacker measures string comparison response latency to iteratively guess HMAC characters. | `MessageDigest.isEqual(a, b)` performs constant-time byte array comparison, preventing timing leakage. |
| **Body Tampering / Re-serialization Drift** | Attacker modifies whitespace or numbers in payload transit, or an intermediary framework reformats JSON. | Verification operates on raw unparsed byte buffers rather than deserialized Jackson objects. |
| **Payload DoS** | Attacker sends multi-megabyte JSON payloads to exhaust heap memory. | Pre-flight size guard enforces `rawPayload.length() <= 262,144` bytes (256 KB) before parsing. |
| **Secret Misconfiguration Bypass** | If environment variable or database setting is null, an unhardened service might accept events without verification. | `resolveWebhookSecret` checks `StringUtils.hasText(secret)`. If missing or empty, it returns `WebhookIngestionResult.rejected("Webhook secret not configured", 400)`. |
| **Amount Tampering** | Attacker pays ₹1.00 on a custom gateway flow and injects a webhook claiming ₹15,000 payment for Enterprise Pro. | Authoritative transaction lookup compares `tx.getAmount()` with the event's `payload.payment.entity.amount`. Any discrepancy throws a non-retryable exception and quarantines the event. |
| **Cross-Tenant Account Spoofing** | Attacker presents a valid payment for Company A and associates it with Company B's checkout session. | Validation checks that `tx.getBillingAccountId()` equals `session.getBillingAccountId()`. Mismatches trigger immediate failure and security quarantining. |

---

## 3. Cryptographic Verification Pipeline

```mermaid
flowchart TD
    Req[Raw HTTP Ingress] --> SizeCheck{Length <= 256 KB?}
    SizeCheck -->|No| R400_Size[Reject 400: Payload Exceeds 256KB]
    SizeCheck -->|Yes| SigCheck{X-Razorpay-Signature Present?}
    
    SigCheck -->|No| R400_Sig[Reject 400: Signature Missing]
    SigCheck -->|Yes| SecCheck{Webhook Secret Configured?}
    
    SecCheck -->|No| R400_Sec[Reject 400: Secret Not Configured FAIL-CLOSED]
    SecCheck -->|Yes| HmacCalc[Compute HMAC-SHA256 over Raw Body]
    
    HmacCalc --> CompCheck{MessageDigest.isEqual Computed vs Header?}
    CompCheck -->|Mismatch| R400_Auth[Reject 400: Invalid Webhook Signature]
    CompCheck -->|Match| PersistInbox[Persist to billing_webhook_events]
    
    PersistInbox --> R200[Return 200 OK to Provider]
```

### 3.1 Implementation Detail (`RazorpayHelperService.java`)

```java
public boolean verifyWebhookSignature(String rawPayload, String signature, String secret) {
    if (!StringUtils.hasText(rawPayload) || !StringUtils.hasText(signature) || !StringUtils.hasText(secret)) {
        return false;
    }
    try {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(secretKey);
        byte[] expectedHash = mac.doFinal(rawPayload.getBytes(StandardCharsets.UTF_8));
        String expectedHex = HexFormat.of().formatHex(expectedHash);
        
        // Constant-time byte comparison prevents timing analysis attacks
        return MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8)
        );
    } catch (Exception e) {
        log.error("Cryptographic signature evaluation exception: {}", e.getMessage());
        return false;
    }
}
```

---

## 4. Authoritative Verification vs Client Signals

A primary security boundary is the strict segregation between client notifications and authoritative verification:

```
[Browser Modal Callback]   --> Treated as UNVERIFIED HINT
                               - May prompt browser UI to display "Payment Pending Confirmation"
                               - NEVER updates subscription status
                               - NEVER grants entitlements

[Provider Webhook / API]   --> Treated as AUTHORITATIVE EVIDENCE
                               - Signature cryptographically verified
                               - Amount matched against internal transaction
                               - Currency matched
                               - Tenant ownership verified
                               - State machine transition executed
```

This ensures that attackers manipulating client-side DOM, inspecting local JavaScript variables, or intercepting browser fetch calls can never obtain unauthorized recruitment capabilities.

