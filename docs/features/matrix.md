# Feature-to-Service & Role Entitlement Matrix

## 1. Role Entitlement Matrix
| Capability | Free | Starter | Professional | Enterprise |
| :--- | :---: | :---: | :---: | :---: |
| Active Job Postings | 3 | 10 | 50 | Unlimited |
| Candidate Search Views / Mo | 50 | 250 | 1,000 | Unlimited |
| Resume Parsers / Mo | 10 | 100 | 500 | 2,500 |
| Blind Screening Mode | No | No | Yes | Yes |
| Custom Interview Scorecards | No | No | Yes | Yes |
| Dedicated Account Manager | No | No | No | Yes |
| Custom SLA & Audit Webhooks | No | No | No | Yes |

## 2. Service Dependency Matrix
| Feature | Primary Spring Boot Service | Database Schema | Cache Tier | External Integration |
| :--- | :--- | :--- | :--- | :--- |
| Job Management | `JobServiceImpl` | `jobs`, `job_authenticity` | Redis (15m TTL) | Search Engine |
| Application Tracking | `JobApplicationServiceImpl` | `job_applications`, `application_audits` | Redis (5m TTL) | Outbox Worker |
| Interview Scheduling | `InterviewServiceImpl` | `interviews`, `interview_slots` | Redis Distributed Lock | Google/Outlook Calendar |
| Billing & Quotas | `SubscriptionArchitectureService` | `subscriptions`, `plan_entitlements` | Redis (1h TTL) | Stripe API |
| Notifications | `NotificationDeliveryServiceImpl` | `notifications`, `notification_templates` | Redis Rate Limiter | SendGrid / Twilio |
