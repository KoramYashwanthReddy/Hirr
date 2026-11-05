# Secret Scanning & Leak Prevention Framework

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50 — Externalized Configuration & Secret Hygiene  
**Scope:** Developer Tooling, Pre-Commit Checks & Build-Time Scanning  

---

## 1. Overview

Preventing accidental secret exposure requires a multi-layered defense spanning developer workstations, automated test suites, CI/CD pipelines, and repository guardrails.

This framework documents the scanning mechanisms, regex pattern rules, safe allowlisting, and remediation procedures for HirrApp.

---

## 2. Multi-Layer Secret Prevention Architecture

```mermaid
graph LR
    A[Developer Workstation] -->|Pre-Commit Hook / Local Test| B[Git Staging Area]
    B -->|Push / Pull Request| C[CI Automated Build]
    C -->|Surefire Test Execution| D[ExternalizedConfigurationAndSecretHygieneTest]
    D -->|Failure Blocks Merge| E[Clean Main Branch]
```

### 2.1 Layer 1: Developer Workstation & `.gitignore`
* `.gitignore` prevents staging `.env`, `application-secrets.yml`, `*.key`, `*.pem`, `*.p12`, `*.jks`.
* Developers use `.env.example` as a template, keeping real `.env` files local and untracked.

### 2.2 Layer 2: Automated Maven Build-Time Scanning
HirrApp embeds secret hygiene assertions directly into JUnit test suites:
* **Test Class:** `ExternalizedConfigurationAndSecretHygieneTest.java` (in `services/hyrrapp-common`)
* **Behavior:** Walks all `*.yaml` and `*.yml` files in the repository. Checks that no unparameterized production credentials exist.
* **Template Validation:** Asserts that `.env.example` contains solely placeholders starting with `your_` for all sensitive keys (`PASSWORD`, `SECRET`, `KEY`).

### 2.3 Layer 3: Runtime Startup Enforcement (`ConfigurationSafetyValidator`)
* Detects prohibited placeholder tokens at runtime in production environments.
* Prohibits weak keys (< 256 bits).
* Fails fast before the Spring web container binds to listening ports.

---

## 3. Secret Detection Patterns & Rules

The following regex patterns are used for programmatic scanning and detection:

| Pattern Name | Regular Expression | Target Finding |
| :--- | :--- | :--- |
| **Unparameterized Secret** | `(?i)(password\|secret\|key)\s*:\s*(?!\$\{)[A-Za-z0-9_!@#$%^&*()+\-=]{8,}` | YAML properties containing literal secret strings rather than `${VAR}` |
| **Private Key Header** | `-----BEGIN\s+(RSA\|EC\|DSA\|OPENSSH\|PGP)?\s*PRIVATE\s+KEY-----` | Cryptographic private keys accidentally placed in source trees |
| **AWS Secret Token** | `(?i)aws(.{0,20})?['"][0-9a-zA-Z/+]{40}['"]` | Hardcoded AWS secret access keys |
| **GitHub Token** | `gh[pousr]_[A-Za-z0-9_]{36,255}` | Hardcoded GitHub personal access tokens |
| **Generic API Key** | `(?i)(api_key\|apikey\|access_token)\s*=\s*['"][a-zA-Z0-9_\-]{20,}['"]` | API keys in shell scripts or source code |

---

## 4. Allowlist & Harmless Example Exclusions

Certain synthetic fixtures are required for automated test suites to verify cryptographic signing, validation failures, and token parsers. The following exclusions are strictly allowlisted:

1. **Synthetic JWT Test Hex Key:**  
   `404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351`  
   *Used exclusively in `src/test/resources/application.yaml` and mock test classes.*
2. **Template Placeholders:**  
   Tokens prefixed with `your_` (e.g. `your_jwt_secret_min_64_hex_chars_here`, `your_database_password_here`).
3. **Local Dev Fallback Key:**  
   `internal-service-secret-key-min-32-chars-long` (permitted only in local dev profiles; explicitly rejected in `prod`).

---

## 5. Secret Incident Response Runbook

If a genuine secret is discovered in version-controlled files:

```mermaid
sequenceDiagram
    participant Dev as Engineer / Auditor
    participant Sec as Security Lead
    participant Owner as Credential Owner
    participant Repo as Git Repository

    Dev->>Sec: 1. Report finding immediately (without reproducing secret value in ticket)
    Sec->>Owner: 2. Request credential rotation / revocation
    Owner->>Owner: 3. Revoke active credential in target provider (DB, Cloud, SMTP)
    Owner->>Sec: 4. Confirm new credential provisioned in Vault
    Sec->>Repo: 5. Replace active file reference with ${ENV_VAR}
    Sec->>Dev: 6. Run regression test suite (verify zero cleartext in git diff)
```

1. **Do Not Print the Secret:** Record file path and line number, but never paste the cleartext secret in tickets, Slack, or documentation.
2. **Rotate First:** Treat the exposed secret as compromised. Immediately rotate the credential in the external provider (database, payment gateway, OAuth console).
3. **Externalize Configuration:** Update the active source/configuration file to read from an environment variable `${VAR}`.
4. **Never Rewrite Git History in Collaborative Branches:** Historical remediation must be handled via credential revocation rather than disruptive force-pushes unless approved by repository leadership.
