# Module 07: Secrets Management & Cryptographic Hygiene

## 1. Executive Summary

This document specifies the secrets management policies, credential inventories, masking safeguards, and key rotation standards enforced across the **HirrApp recruitment platform**.

Production secrets (passwords, private keys, JWT signing keys, and service authentication keys) must never be committed to Git version control, embedded in client-facing frontend assets, or exposed through administrative diagnostic endpoints. Module 07 establishes automated hygiene checks, strict property masking, and secure deployment templates to ensure comprehensive credential safety.

---

## 2. Sensitive Configuration Inventory

The following table catalogs all sensitive credentials consumed by HirrApp services. **No cleartext production values are committed in the repository or stored in documentation.**

| Configuration Key | Environment Variable | Consuming Component | Sensitivity Tier | Approved Secret Delivery Source |
| :--- | :--- | :--- | :--- | :--- |
| `spring.datasource.password` | `SPRING_DATASOURCE_PASSWORD` / `DB_PASSWORD` | HikariCP DataSource | Critical (DB Root) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `hyrrapp.jwt.secret` | `JWT_SECRET` | `JwtTokenProvider`, Gateway | Critical (Auth Token) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `hyrrapp.services.internal-service-key` | `HYRRAPP_INTERNAL_SERVICE_KEY` | `InternalServiceSecurityFilter`, Interceptors | Critical (Service Auth) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `spring.data.redis.password` | `REDIS_PASSWORD` | Lettuce Connection Factory | High (Cache/Token) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `spring.mail.password` | `SPRING_MAIL_PASSWORD` / `MAIL_PASSWORD` | JavaMailSender | High (Email SMTP) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `hyrrapp.oauth.google.client-secret` | `HYRRAPP_OAUTH_GOOGLE_CLIENT_SECRET` | Google OAuth Service | High (3P Identity) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `hyrrapp.oauth.microsoft.client-secret` | `HYRRAPP_OAUTH_MICROSOFT_CLIENT_SECRET` | Microsoft OAuth Service | High (3P Identity) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `hyrrapp.calendar.google.client-secret` | `GOOGLE_CLIENT_SECRET` | Google Calendar Service | High (3P API) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |
| `hyrrapp.calendar.microsoft.client-secret` | `MICROSOFT_CLIENT_SECRET` | Microsoft Calendar Service | High (3P API) | Platform Secret / Vault (`hyrrapp-backend-secrets`) |

---

## 3. Approved Secrets Delivery Mechanism

### 3.1 Production Environment
In Kubernetes and containerized staging/production environments:
- Secrets are managed externally in a dedicated KMS / Secrets Manager (e.g., HashiCorp Vault, AWS Secrets Manager, GCP Secret Manager).
- Secrets are projected into the namespace as Kubernetes `Secret` objects using the External Secrets Operator or SealedSecrets.
- The backend deployment (`deploy/k8s/04-backend-deployment.yaml`) binds secrets into the application container via `envFrom`:
  ```yaml
  envFrom:
    - configMapRef:
        name: hirrapp-backend-config
    - secretRef:
        name: hirrapp-backend-secrets
  ```
- Cleartext values are never checked into Git. The provided template ([`deploy/k8s/03-secret-template.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/deploy/k8s/03-secret-template.yaml)) contains only placeholder values prefixed with `CHANGE_ME_`.

### 3.2 Local Development Environment
- Developers configure a local `.env` file copied from [`.env.example`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.env.example).
- `.env` files are strictly excluded from version control by [`.gitignore`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.gitignore).
- All secret properties in `.env.example` use obvious, non-production placeholder strings starting with `your_` (e.g. `your_jwt_secret_min_64_hex_chars_here`).

---

## 4. Credential Masking & Diagnostic Safeguards

To prevent inadvertent credential leakage in logs, thread dumps, exception traces, or diagnostic dumps:

### 4.1 Masking Implementation ([`ConfigurationSafetyValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/ConfigurationSafetyValidator.java))
```java
public static String maskSecret(String secret) {
    if (secret == null || secret.isBlank()) {
        return "[EMPTY]";
    }
    return "[PROTECTED - " + secret.trim().length() + " chars]";
}
```
Any logging of configuration status outputs the masked descriptor (e.g. `[PROTECTED - 64 chars]`), confirming the key is loaded with sufficient length without revealing its plaintext bits.

### 4.2 Sensitive Log Redaction ([`SensitiveDataRedactor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java))
All HTTP logging filters and exception handlers pass message strings through `SensitiveDataRedactor`, which utilizes regular expressions to scrub keys, passwords, bearer tokens, and OAuth secrets before writing to console or file outputs.

### 4.3 Spring Actuator Endpoint Security
In `application-prod.yaml`:
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: when_authorized
      roles: "ADMIN,SUPER_ADMIN"
```
The `env`, `beans`, `configprops`, and `heapdump` actuator endpoints are **not exposed** over HTTP in production, preventing unauthorized discovery of runtime environment variables.

---

## 5. Secret Rotation Protocol

### 5.1 JWT Signing Key Rotation (Zero-Downtime)
1. **Multi-Key Verification Support**: The JWT validator is configured to maintain a primary signing key and a secondary verification key list.
2. **Phase 1 (Distribution)**: Deploy new secret as `JWT_SECRET_SECONDARY` across all services.
3. **Phase 2 (Cutover)**: Promote `JWT_SECRET_SECONDARY` to primary signing key `JWT_SECRET`. Tokens signed with the previous key continue to be accepted for verification during their 24-hour TTL window (`JWT_EXPIRATION_MS: 86400000`).
4. **Phase 3 (Decommission)**: After 24 hours, remove the old key from the secondary verification list.

### 5.2 Internal Service HMAC Key Rotation
1. Deploy updated `HYRRAPP_INTERNAL_SERVICE_KEY` simultaneously to `hyrrapp-gateway`, `hyrrapp-common`, and backend services during a scheduled maintenance window, or utilize the fallback PSK during rolling deployment.
2. Verify all `/internal/**` communication paths using the automated health probes.

---

## 6. Repository & Frontend Exposure Audit

As certified by automated tests in [`Module07ExternalizedConfigurationAndSecretHygieneTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/config/Module07ExternalizedConfigurationAndSecretHygieneTest.java):
1. **Committed YAML Hygiene**: All `application*.yaml` files contain parameterized variable references (`${...}`) or safe local defaults; zero production passwords exist in committed YAML.
2. **Git Ignore Invariants**: `.gitignore` comprehensively ignores `.env`, `.env.*`, `application-local.*`, `application-secrets.*`, `*.pem`, `*.key`, `*.p12`, `*.jks`, and `*.crt`.
3. **Frontend Asset Cleanliness**: Automated string search across all HTML, CSS, and Vanilla JavaScript files in `frontend/` confirmed zero server-side credentials, private keys, or internal API tokens.

