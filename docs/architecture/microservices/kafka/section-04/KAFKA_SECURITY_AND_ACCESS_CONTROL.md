# KAFKA SECURITY & ACCESS CONTROL

## Module 20: Authentication, Encryption, ACLs & Secret Management

---

## 1. Transport Security & Authentication

* **Production Environments:**
  - `security.protocol`: `SASL_SSL` (encrypted over TLS 1.3).
  - `sasl.mechanism`: `SCRAM-SHA-512` (salted challenge response authentication).
* **Local Development & Ephemeral Testing:**
  - `security.protocol`: `PLAINTEXT` (allowed strictly on isolated bridge network `hyrrapp-ms-net` on port 9094).

---

## 2. Topic Access Control (ACLs)

Least-privilege ACL rules per service principal:

| Service Principal | Authorized Actions | Target Resource |
| :--- | :--- | :--- |
| `User:job-service` | `WRITE`, `DESCRIBE` | Topic: `hyrrapp.jobs.*` |
| `User:application-service` | `WRITE`, `DESCRIBE` | Topic: `hyrrapp.application.*` |
| `User:application-service` | `READ`, `DESCRIBE` | Topic: `hyrrapp.jobs.*` |
| `User:notification-service` | `READ`, `DESCRIBE` | Topics: `hyrrapp.*.v1` |
| `User:relay-worker` | `WRITE`, `DESCRIBE` | Topics: `hyrrapp.*` |

---

## 3. Secret Hygiene

* Credentials, truststore passwords, and JAAS configurations are injected exclusively via environment variables (`HIRR_KAFKA_SASL_JAAS_CONFIG`).
* `KafkaPlatformProperties.toString()` explicitly masks all credentials as `[REDACTED]` to prevent credential leakage in logs or Actuator dumps.\n