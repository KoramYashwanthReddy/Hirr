# Module 28: Candidate, Recruiter & Interview Communication Management
## Channel Provider Integration

### 1. Multi-Channel Dispatch Pipeline
Module 28 coordinates delivery through two core channels:
1. **In-App Notification Dispatcher**: Interfaces with `NotificationService` to write directly to the user's interactive notification inbox and trigger real-time updates.
2. **Email Dispatcher**: Interfaces with `EmailCommunicationService` to format MIME messages, populate HTML templates, and route through corporate SMTP/SES/SendGrid gateways.

---

### 2. In-App Notification Integration
In-App notifications are dispatched using `CreateNotificationCommand`:
```java
notifService.createNotification(CreateNotificationCommand.builder()
        .userId(comm.getRecipientUserId())
        .type(mapCategoryToNotificationType(comm.getCategory()))
        .title(comm.getSubject())
        .message(comm.getContent())
        .relatedResourceId(comm.getId())
        .relatedResourceType(RelatedResourceType.APPLICATION)
        .build());
```

#### Category to NotificationType Mapping
- `APPLICATION_STATUS` -> `NotificationType.APPLICATION_STATUS_CHANGED`
- `INTERVIEW_INVITATION` -> `NotificationType.INTERVIEW_INVITATION_RECEIVED`
- `INTERVIEW_SCHEDULE_CHANGE` -> `NotificationType.INTERVIEW_RESCHEDULED`
- `INTERVIEW_CANCELLATION` -> `NotificationType.INTERVIEW_CANCELLED`
- `INTERVIEW_REMINDER` -> `NotificationType.INTERVIEW_REMINDER`
- `OFFER_NOTIFICATION` -> `NotificationType.OFFER_RECEIVED`
- `OFFER_REMINDER` -> `NotificationType.OFFER_REMINDER`
- `OFFER_NEGOTIATION` -> `NotificationType.OFFER_NEGOTIATION_UPDATE`
- `PRE_HIRE_VERIFICATION` -> `NotificationType.PRE_HIRE_VERIFICATION_INITIATED`
- `PRE_HIRE_ADDITIONAL_INFO` -> `NotificationType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED`
- `FINAL_HIRING_CONFIRMATION` -> `NotificationType.FINAL_HIRING_CONFIRMED`
- `GENERAL_CORRESPONDENCE` -> `NotificationType.GENERAL`

---

### 3. Email Gateway Integration
Emails are formatted and dispatched via `SendEmailRequest`:
```java
Map<String, Object> vars = new HashMap<>();
vars.put("message", comm.getContent());
vars.put("title", comm.getSubject());
vars.put("subject", comm.getSubject());
vars.put("recipientName", comm.getRecipientName());

EmailResponse emailResp = emailService.sendEmail(SendEmailRequest.builder()
        .recipientEmail(comm.getRecipientEmail())
        .recipientName(comm.getRecipientName())
        .subject(comm.getSubject())
        .emailType(mapCategoryToEmailType(comm.getCategory()))
        .templateVariables(vars)
        .build());
```

#### Category to EmailType Mapping
- `APPLICATION_STATUS` -> `EmailType.APPLICATION_STATUS_CHANGED`
- `INTERVIEW_INVITATION` -> `EmailType.INTERVIEW_CREATED`
- `INTERVIEW_SCHEDULE_CHANGE` -> `EmailType.INTERVIEW_RESCHEDULED`
- `INTERVIEW_CANCELLATION` -> `EmailType.INTERVIEW_CANCELLED`
- `INTERVIEW_REMINDER` -> `EmailType.INTERVIEW_REMINDER`
- `OFFER_NOTIFICATION` -> `EmailType.OFFER_DELIVERED`
- `OFFER_REMINDER`, `OFFER_NEGOTIATION` -> `EmailType.OFFER_NEGOTIATION_SUBMITTED`
- `PRE_HIRE_VERIFICATION` -> `EmailType.PRE_HIRE_VERIFICATION_INITIATED`
- `PRE_HIRE_ADDITIONAL_INFO` -> `EmailType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED`
- `FINAL_HIRING_CONFIRMATION` -> `EmailType.FINAL_HIRING_CONFIRMED`
- `GENERAL_CORRESPONDENCE` -> `EmailType.GENERAL`

---

### 4. Decoupled Resilience and Error Handling
When a channel fails (e.g. SMTP connection timeout, external service rate limiting):
- An explicit delivery attempt is saved to `recruitment_communication_delivery_attempts` with status `FAILED` and the raw exception message.
- The parent communication delivery status remains tracked with the latest error reason.
- The recruitment business transaction (such as scheduling the interview or finalizing an offer) is NOT rolled back.
- Recruiters can inspect the failure in the UI and trigger an explicit resend.

