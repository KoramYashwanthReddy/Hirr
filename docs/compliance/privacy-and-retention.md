# Privacy, PII & Retention Controls

- **Upload & Attachment Boundaries:** `spring.servlet.multipart.max-file-size: 10MB` (`application.yaml`); runtime storage paths (`data/documents`, `data/company-branding`, `data/invoices`, `data/support-attachments`) are excluded from git (`.gitignore`, preserving test fixture `data/documents/users/61/`).
- **Password & Token Hygiene:** `StrongPasswordValidator`, `CompromisedPasswordChecker`, `DisposableEmailDomainPolicy` (`com.hyrrapp.common.security` / `validation`), and hashed refresh/reset tokens (`auth_refresh_tokens`, `V1_1__durable_password_reset_tokens.sql`).
- **Evidence & Retention Modules:** `com.hyrrapp.common.privacy`, `com.hyrrapp.modules.support` evidence retention (`frontend/tests/support-evidence-retention-governance.test.mjs`), and `ConfigurationSafetyValidator` (fails closed on unsafe production defaults).
