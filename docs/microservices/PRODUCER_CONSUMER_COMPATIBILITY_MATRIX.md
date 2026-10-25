# Producer-Consumer Compatibility Matrix

| Event Type | Producer Service | Consumer Service | Compatibility Expectation | Ordering / Partition Key | Idempotency Key | Contract Test Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `job.published` | `hyrrapp-job-service` | `hyrrapp-application-service` | Additive Minor Evolution | `jobId` | `eventId` | VERIFIED (Group C/E) |
| `job.published` | `hyrrapp-job-service` | `hyrrapp-notification-service` | Additive Minor Evolution | `jobId` | `eventId` | VERIFIED (Group C/E) |
| `job.form.version.published` | `hyrrapp-job-service` | `hyrrapp-application-service` | Strict Version Pinning | `formId` | `eventId` | VERIFIED (Group F) |
| `application.submitted` | `hyrrapp-application-service` | `hyrrapp-notification-service` | Additive Minor Evolution | `applicationId` | `eventId` | VERIFIED (Group C/E) |
| `application.submitted` | `hyrrapp-application-service` | `hyrrapp-interview-service` | Additive Minor Evolution | `applicationId` | `eventId` | VERIFIED (Group C/E) |
| `application.stage.changed` | `hyrrapp-application-service` | `hyrrapp-notification-service` | Additive Minor Evolution | `applicationId` | `eventId` | VERIFIED (Group C/E) |
| `interview.scheduled` | `hyrrapp-interview-service` | `hyrrapp-application-service` | Additive Minor Evolution | `interviewId` | `eventId` | VERIFIED (Group C/D) |
| `company.verified` | `hyrrapp-company-service` | `hyrrapp-billing-service` | Additive Minor Evolution | `companyId` | `eventId` | VERIFIED (Group C/D) |
| `subscription.activated` | `hyrrapp-billing-service` | `hyrrapp-job-service` | Additive Minor Evolution | `subscriptionId` | `eventId` | VERIFIED (Group C/D) |
| `user.registered` | `hyrrapp-identity-service` | `hyrrapp-notification-service` | Additive Minor Evolution | `userId` | `eventId` | VERIFIED (Group C/E) |
| `notification.dispatched` | `hyrrapp-notification-service` | `hyrrapp-analytics-service` | Additive Minor Evolution | `notificationId` | `eventId` | VERIFIED (Group C/D) |\n