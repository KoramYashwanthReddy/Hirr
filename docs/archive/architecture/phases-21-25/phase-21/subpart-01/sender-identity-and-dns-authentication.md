# Module 21 — Sender Identity and DNS Authentication (SPF / DKIM / DMARC)

## 1. Configured Sender Identity & Authorization

- **Default From Address**: `no-reply@hyrrapp.com` (`HirrApp Enterprise Workspace`)
- **Approved Sender Allowlist**: `no-reply@hyrrapp.com`, `no-reply@hirrapp.com`, `security@hyrrapp.com`, `security@hirrapp.com`, `notifications@hyrrapp.com`, `notifications@hirrapp.com`
- **Authorization Enforcement**: [`SenderAuthenticationAndDnsVerifier.isSenderAuthorized(...)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/SenderAuthenticationAndDnsVerifier.java#L73-L90) rejects any caller-supplied `requestedFromAddress` outside the approved allowlist with `EmailDeliveryErrorCode.UNAUTHORIZED_SENDER`.

---

## 2. SPF, DKIM, and DMARC Configuration & Verification Guide

### 2.1 SPF (`hyrrapp.com`)
- **Rule**: Exactly **one** `v=spf1` TXT record may exist on `hyrrapp.com` (RFC 7208 Section 3.2). Multiple `v=spf1` records trigger an immediate `permerror` (`PERMERROR_MULTIPLE_SPF`).
- **Inspection Command**: `nslookup -type=txt hyrrapp.com`
- **Required Template (once provider is provisioned)**:
  ```text
  hyrrapp.com. 3600 IN TXT "v=spf1 include:<provider-spf-domain> -all"
  ```
- **Verifier Enforcement**: `SenderAuthenticationAndDnsVerifier.evaluateSpfRecords(...)` rejects missing SPF (`MISSING_RECORD`), multiple SPF records (`PERMERROR_MULTIPLE_SPF`), and unsafe `+all` (`MALFORMED_OR_UNSAFE`).

### 2.2 DKIM (`hirrapp-s1._domainkey.hyrrapp.com`)
- **Rule**: Publish only the 2048-bit RSA public key (`v=DKIM1; k=rsa; p=<base64-public-key>`) supplied by the SMTP provider at `<selector>._domainkey.hyrrapp.com`. Never publish private keys in DNS, logs, or source control.
- **Inspection Command**: `nslookup -type=txt hirrapp-s1._domainkey.hyrrapp.com`
- **Verifier Enforcement**: `SenderAuthenticationAndDnsVerifier.evaluateDkimRecords(...)` validates `v=DKIM1` and non-empty `p=`, and flags any accidental private key exposure (`PRIVATE KEY`) as a critical error.

### 2.3 DMARC (`_dmarc.hyrrapp.com`)
- **Safe Staged Rollout**:
  1. **Stage 1 (Monitoring)**: `v=DMARC1; p=none; adkim=r; aspf=r; rua=mailto:dmarc-reports@hyrrapp.com`
  2. **Stage 2 (Quarantine)**: `v=DMARC1; p=quarantine; pct=25; adkim=s; aspf=s; rua=mailto:dmarc-reports@hyrrapp.com`
  3. **Stage 3 (Enforcement)**: `v=DMARC1; p=reject; adkim=s; aspf=s; rua=mailto:dmarc-reports@hyrrapp.com`
- **Inspection Command**: `nslookup -type=txt _dmarc.hyrrapp.com`

---

## 3. Live DNS Verification Posture

- **Status**: `BLOCKED` (External DNS / Domain Ownership Prerequisite)
- **Evidence**: Live inspection via `SenderAuthenticationAndDnsVerifier.inspectLiveDomainAuthentication()` executes bounded JNDI `TXT` lookups for `hyrrapp.com`, `hirrapp-s1._domainkey.hyrrapp.com`, and `_dmarc.hyrrapp.com` and truthfully reports `overallReadiness = "BLOCKED"` until production DNS records and SMTP provider credentials are provisioned by infrastructure operations.

