## 2026-10-11 - Hardcoded Fallback Credentials in Configuration
**Vulnerability:** Hardcoded database and SMTP credentials (including plain text password and Gmail App Password) were exposed as default fallback values in `src/main/resources/application.yaml`.
**Learning:** Developers added local environment defaults directly in committed configuration files as fallbacks in property expressions like `${SPRING_MAIL_PASSWORD:${MAIL_PASSWORD:secret}}`.
**Prevention:** Always use environment variables without sensitive plain text fallbacks in committed configuration files, or use test-specific application configs for development.
