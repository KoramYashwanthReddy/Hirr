# Module 21 — Provider Integration and Configuration

## 1. Selected Provider Implementation

- **Adapter**: [`JakartaSmtpEmailProviderAdapter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/JakartaSmtpEmailProviderAdapter.java) backed by `org.springframework.boot:spring-boot-starter-mail` (`JavaMailSender` / Jakarta Mail).
- **Rationale**: Reuses the existing verified dependency in `services/hyrrapp-notification-service/pom.xml` without introducing redundant third-party HTTP SDKs, while providing a clean [`EmailDeliveryProviderAdapter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/delivery/EmailDeliveryProviderAdapter.java) interface ready for Module 22 multi-provider failover.

---

## 2. Externalized Configuration (`NotificationEmailProperties`)

Configured via [`NotificationEmailProperties`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/config/NotificationEmailProperties.java) under prefix `hyrrapp.email.*` and standard Spring Mail environment variables:

| Property / Environment Variable | Default | Purpose |
|---|---|---|
| `hyrrapp.email.enabled` (`HYRRAPP_EMAIL_ENABLED`) | `false` | Enables live SMTP dispatch; when `false`, operates in `LOCAL_SANDBOX_CAPTURE` mode |
| `hyrrapp.email.environment-mode` (`HYRRAPP_EMAIL_ENVIRONMENT_MODE`) | `SANDBOX` | `SANDBOX` or `PRODUCTION` (enforces fail-closed TLS verification in `PRODUCTION`) |
| `hyrrapp.email.provider-id` | `JAKARTA_SMTP` | Logical provider identifier recorded on delivery records |
| `hyrrapp.email.from` | `no-reply@hyrrapp.com` | Default authorized platform sender address |
| `hyrrapp.email.from-name` | `HirrApp Enterprise Workspace` | Default sender display name |
| `hyrrapp.email.reply-to` | `support@hyrrapp.com` | Default Reply-To address |
| `hyrrapp.email.verified-domain` | `hyrrapp.com` | Target domain for SPF/DKIM/DMARC verification |
| `hyrrapp.email.dkim-selector` | `hirrapp-s1` | Configured DKIM selector (`hirrapp-s1._domainkey.hyrrapp.com`) |
| `hyrrapp.email.require-tls` | `true` | Requires STARTTLS / implicit TLS; cannot be disabled in `PRODUCTION` |
| `hyrrapp.email.verify-server-certificate` | `true` | Requires X.509 certificate verification; cannot be disabled in `PRODUCTION` |
| `hyrrapp.email.connection-timeout-ms` | `5000` | Bounded SMTP TCP connection timeout (ms) |
| `hyrrapp.email.read-timeout-ms` | `5000` | Bounded SMTP socket read timeout (ms) |
| `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` / `SPRING_MAIL_USERNAME` / `SPRING_MAIL_PASSWORD` | Externalized | Standard Spring Boot Mail SMTP credentials (never stored in Git) |

