# Module 13: Cryptographic Verification and Security Engine

## 1. Cryptographic Signature Algorithm & MAC Construction

HirrApp integrates with Razorpay as its primary payment provider while architecting for generic multi-provider verification. Razorpay utilizes an HMAC-SHA256 signature scheme to authenticate client callbacks.

### 1.1 Specification

- **Algorithm**: `HmacSHA256`
- **Key**: Configured provider secret (`app.payment.razorpay.key-secret`)
- **Canonical Payload Construction**: `orderId + "|" + paymentId`
- **Byte Encoding**: UTF-8
- **Encoding of Digest**: Lowercase Hexadecimal (64 characters)

### 1.2 Constant-Time Byte Comparison

Ordinary `String.equals(other)` or `String.equalsIgnoreCase(other)` short-circuits on the first mismatched character. In a payment gateway verification endpoint, this microsecond difference allows an attacker to mount a remote timing attack, guessing valid HMAC signatures byte-by-byte.

HirrApp eliminates timing attack vulnerabilities by utilizing Java's standard cryptographic constant-time comparison:

```java
public static boolean constantTimeEquals(String expectedHex, String providedHex) {
    if (expectedHex == null || providedHex == null) {
        return false;
    }
    byte[] a = expectedHex.toLowerCase().getBytes(StandardCharsets.UTF_8);
    byte[] b = providedHex.toLowerCase().getBytes(StandardCharsets.UTF_8);
    return MessageDigest.isEqual(a, b);
}
```

`MessageDigest.isEqual` runs in constant time regardless of where or whether byte mismatches occur, completely mitigating timing side channels.

---

## 2. Fail-Closed Principles

Security mechanisms must never fail open (e.g., if a secret is null or verification server encounters an unhandled exception).

1. **Missing or Blank Secret**: If `key-secret` is null or empty string, verification is strictly rejected with `PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET`.
2. **Missing or Blank Signature**: Null, empty, or whitespace signatures immediately yield `INVALID_SIGNATURE`.
3. **Modified Payload**: Any alteration in `orderId` or `paymentId` produces a completely different digest and is rejected.
4. **Malformed Hex**: Non-hex characters or truncated strings are rejected.
5. **Exception Handling**: Unhandled exceptions during cryptographic calculation throw `PaymentVerificationSecurityException` with a fail-closed status.

---

## 3. Authoritative Server-Side Invariants

A valid signature only proves that the payment gateway issued the payload. It does *not* prove that:
- The payment was for the expected product or plan.
- The amount matches the authoritative server-side pricing snapshot.
- The currency matches.
- The payment belongs to the authenticated user.

Therefore, `PaymentVerificationService` performs strict server-to-server invariant validation:

```java
// 1. Order Association
if (!transaction.getProviderOrderId().equals(command.getProviderOrderId())) {
    return PaymentVerificationResult.failure(PaymentVerificationOutcome.ORDER_MISMATCH, ...);
}

// 2. Amount Validation (Exact BigDecimal compareTo)
if (expectedAmount.compareTo(authoritativeAmount) != 0) {
    return PaymentVerificationResult.failure(PaymentVerificationOutcome.AMOUNT_MISMATCH, ...);
}

// 3. Currency Validation
if (!expectedCurrency.equalsIgnoreCase(authoritativeCurrency)) {
    return PaymentVerificationResult.failure(PaymentVerificationOutcome.CURRENCY_MISMATCH, ...);
}
```

---

## 4. Replay & Duplicate Callback Defense

Payment callbacks can be replayed due to network retries, browser refreshes, or malicious resubmission.
If a transaction has already reached terminal status `PaymentStatus.SUCCEEDED` with a valid verification outcome:

1. `PaymentVerificationServiceImpl` detects the terminal state.
2. It returns `PaymentVerificationOutcome.ALREADY_PROCESSED` with `isVerified() == true`.
3. It avoids mutating the database or triggering duplicate subscription extension, duplicate invoices, or duplicate entitlement grants.
