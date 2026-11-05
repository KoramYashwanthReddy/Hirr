# Module 18 — Template Rendering & Variable Contracts

## 1. Canonical Template Registry

[`EmailTemplateRenderingEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailTemplateRenderingEngine.java) defines 7 canonical, versioned (`v1`) templates covering all 55 `NotificationType` values in `hyrrapp-notification-service`:

| Template ID | Version | Family | Default Purpose | Required Variables | Optional Variables | Default Badge Tone |
|---|---|---|---|---|---|---|
| `tpl-security-alert-v1` | `v1` | `AUTHENTICATION_AND_SECURITY` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `title`, `message` | `recipientName`, `securityCallout`, `primaryCtaUrl`, `referenceCode`, `eventTimestamp` | `DANGER` |
| `tpl-verification-workflow-v1` | `v1` | `COMPANY_VERIFICATION` | `VERIFICATION_WORKFLOW` | `title`, `message` | `recipientName`, `companyName`, `stageName`, `caseStatus`, `primaryCtaUrl`, `referenceCode` | `INFO` |
| `tpl-application-update-v1` | `v1` | `RECRUITMENT_APPLICATION` | `RECRUITMENT_TRANSACTIONAL` | `title`, `message` | `recipientName`, `jobTitle`, `companyName`, `applicationStatus`, `primaryCtaUrl`, `referenceCode` | `INFO` |
| `tpl-interview-schedule-v1` | `v1` | `INTERVIEW_WORKFLOW` | `RECRUITMENT_TRANSACTIONAL` | `title`, `message` | `recipientName`, `jobTitle`, `interviewFormat`, `scheduledTime`, `primaryCtaUrl`, `referenceCode` | `SUCCESS` |
| `tpl-calendar-reminder-v1` | `v1` | `CALENDAR_AND_REMINDER` | `SCHEDULE_AND_REMINDER` | `title`, `message` | `recipientName`, `eventTitle`, `eventTime`, `organizerName`, `primaryCtaUrl`, `referenceCode` | `WARNING` |
| `tpl-company-invitation-v1` | `v1` | `TEAM_INVITATION` | `RECRUITMENT_TRANSACTIONAL` | `title`, `message` | `recipientName`, `companyName`, `invitedRole`, `inviterName`, `primaryCtaUrl`, `referenceCode` | `INFO` |
| `tpl-general-notice-v1` | `v1` | `GENERAL_NOTIFICATION` | `OPTIONAL_GENERAL_AND_SOCIAL` | `title`, `message` | `recipientName`, `primaryCtaUrl`, `secondaryLinkUrl`, `referenceCode` | `INFO` |

---

## 2. Explicit Error Taxonomy (`EmailRenderErrorCode`)

Instead of silently outputting blank strings or raw `{{variable}}` tokens, [`EmailTemplateRenderingEngine`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailTemplateRenderingEngine.java) throws [`EmailRenderingException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/email/EmailRenderingException.java) mapped to HTTP `400 Bad Request` by [`NotificationExceptionHandler`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/config/NotificationExceptionHandler.java):

- `UNKNOWN_TEMPLATE`: Unregistered template identifier.
- `UNSUPPORTED_VERSION`: Requested version does not match registered template version (`v1`).
- `UNSUPPORTED_LOCALE`: Reserved for strict locale validation modes when fallback is disabled.
- `MISSING_REQUIRED_VARIABLE`: Required field (`title`, `message`, or template-specific required variable) is null or blank.
- `INVALID_VARIABLE_VALUE`: Input contains unresolved `{{...}}` template syntax.
- `UNSAFE_URL_REJECTED`: URL uses a disallowed scheme (`javascript:`, `data:`, `vbscript:`, `file:`), protocol-relative path (`//`), CR/LF control characters, or an untrusted external domain.
- `HEADER_INJECTION_DETECTED`: Subject line contains `\r`, `\n`, or ASCII control characters.
- `UNTRUSTED_MARKUP_REJECTED`: Request attempts to pass raw HTML variable keys (`*Html`, `*rawContent`).

