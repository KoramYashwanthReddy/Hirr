# Module 27 — Module 28 Communication & Notifications Integration Report

## 1. Scope
Module 27 triggers multi-channel notifications and transactional emails across all critical lifecycle events in pre-hire verification and final hiring confirmation.

## 2. Notification Event Catalog

| Event Name | `NotificationType` | `EmailType` | Target Recipient | Trigger Condition |
| :--- | :--- | :--- | :--- | :--- |
| **Workflow Initiated** | `PRE_HIRE_VERIFICATION_INITIATED` | `PRE_HIRE_VERIFICATION_INITIATED` | Candidate | Pre-hire workflow created for accepted offer. |
| **Additional Info Needed** | `PRE_HIRE_ADDITIONAL_INFO_REQUIRED` | `PRE_HIRE_ADDITIONAL_INFO_REQUIRED` | Candidate | Reviewer requests updated/additional evidence. |
| **Prerequisite Verified** | `PRE_HIRE_CASE_VERIFIED` | N/A (In-app) | Candidate | Reviewer marks a prerequisite VERIFIED. |
| **Prerequisite Failed** | `PRE_HIRE_CASE_FAILED` | N/A (In-app) | Candidate | Reviewer records a FAILED outcome. |
| **Final Hiring Confirmed** | `FINAL_HIRING_CONFIRMED` | `FINAL_HIRING_CONFIRMED` | Candidate & Hiring Team | Final hiring confirmation executed. |

## 3. Resilience & Decoupling
- `NotificationService` and `EmailCommunicationService` are injected via Spring `ObjectProvider`:
  - `ObjectProvider<NotificationService> notificationServiceProvider`
  - `ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider`
- All notification dispatches are wrapped in non-blocking try-catch blocks to prevent email provider network timeouts from rolling back core database transactions.

