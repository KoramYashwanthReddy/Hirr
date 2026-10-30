# Module 34 — Email Delivery & Template Management

## 1. Out-of-Transaction Delivery
Email delivery interacts with external SMTP servers or transactional mail providers (e.g. SendGrid, Amazon SES). In accordance with enterprise best practices:
- External network requests are never executed inside open PostgreSQL transactions.
- In `RecruitmentNotificationServiceImpl` and `RecruitmentNotificationDispatchJobHandler`, the initial delivery record is staged, the transaction committed or closed, the SMTP invocation dispatched, and the resulting provider message ID or error status recorded in an isolated follow-up update.

## 2. Template Resolution & Sanitization
Email notifications leverage predefined templates from `EmailTemplateService`:
- Variable substitution supports candidate names, job titles, salary amounts, expiration dates, and interview links.
- All template inputs are HTML-escaped to prevent script injection in email clients.
- If email delivery fails, the raw payload remains durable in the delivery entity for safe re-dispatch.

