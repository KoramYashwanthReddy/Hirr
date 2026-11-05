# Frontend API Route Mapping

## 1. Overview & Architecture

The HirrApp frontend client architecture utilizes Vanilla JavaScript ES modules centered around an adapter pattern (`src/main/resources/static/js/api/adapters/`).
All HTTP requests flow through [`httpClient`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/http-client.js), which attaches:
- Authorization header (`Bearer <JWT>` from `authManager`)
- Dynamic base URL prefix (`apiConfig.getBaseUrl()`)
- Version prefix (`/api/v1` when enabled)

---

## 2. Comprehensive Frontend Adapter to Gateway & Backend Mapping

### 2.1 Authentication Adapter (`auth.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `login` | POST | `/api/auth/login` | `auth` | `core` | `AuthController.login` |
| `register` | POST | `/api/auth/register` | `auth` | `core` | `AuthController.register` |
| `getCurrentUser` | GET | `/api/auth/me` | `auth` | `core` | `AuthController.getCurrentUser` |
| `forgotPassword` | POST | `/api/auth/forgot-password` | `auth` | `core` | `AuthController.forgotPassword` |
| `resetPassword` | POST | `/api/auth/reset-password` | `auth` | `core` | `AuthController.resetPassword` |
| `getSessions` | GET | `/api/auth/sessions` | `auth` | `core` | `AuthController.getSessions` |
| `revokeSession` | DELETE | `/api/auth/sessions/{id}` | `auth` | `core` | `AuthController.revokeSession` |

### 2.2 Jobs & Dynamic Form Adapter (`jobs.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `searchJobs` | GET | `/api/v1/jobs` | `jobs-v1` | `core` | `JobPostingController.search` |
| `searchJobs` (fallback)| GET | `/api/jobs` | `jobs` | `core` | `JobPostingController.searchLegacy` |
| `getJobById` | GET | `/api/v1/jobs/{id}` | `jobs-v1` | `core` | `JobPostingController.getById` |
| `getSearchFilterSummary`| GET | `/api/v1/jobs/search/filters` | `jobs-v1` | `core` | `JobPostingController.filters` |
| `getJobPreferences` | GET | `/api/users/me/job-preferences` | `users` | `core` | `JobPreferenceController.get` |
| `saveJobPreferences`| PUT | `/api/users/me/job-preferences` | `users` | `core` | `JobPreferenceController.save` |
| `getPublishedFormForJob`| GET | `/api/jobs/{jobId}/application-form` | `jobs` | `core` | `DynamicJobFormController.getPublishedForm` |
| `validateJobFormSubmission`| POST | `/api/jobs/{jobId}/application-form/validate` | `jobs` | `core` | `DynamicJobFormController.validateAnswers` |
| `createJobForm` | POST | `/api/company/{companyId}/forms` | `company` | `core` | `DynamicJobFormController.createDraftForm` |
| `getJobForm` | GET | `/api/company/{companyId}/forms/{formId}` | `company` | `core` | `DynamicJobFormController.getForm` |
| `updateDraftJobForm` | PUT | `/api/company/{companyId}/forms/{formId}` | `company` | `core` | `DynamicJobFormController.updateDraft` |
| `publishJobForm` | POST | `/api/company/{companyId}/forms/{formId}/publish` | `company` | `core` | `DynamicJobFormController.publishForm` |

### 2.3 Applications Adapter (`applications.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `applyForJob` (multipart)| POST | `/api/jobs/{jobId}/apply` | `jobs` | `core` | `ApplicationSubmissionController.apply` |
| `applyForJob` (json) | POST | `/api/applications` | `applications` | `core` | `JobApplicationController.create` |
| `getMyApplications` | GET | `/api/applications` | `applications` | `core` | `JobApplicationController.getMyApplications` |
| `getApplicationById` | GET | `/api/applications/{id}` | `applications` | `core` | `JobApplicationController.getById` |
| `getApplicationsForJob` | GET | `/api/jobs/{jobId}/applications` | `jobs` | `core` | `JobApplicationController.getForJob` |
| `updateApplicationStatus` | PUT | `/api/applications/{id}/status` | `applications` | `core` | `JobApplicationController.updateStatus` |

### 2.4 Company Adapter (`company.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `getCompanyProfile` | GET | `/api/companies/{companyId}` | `companies` | `core` | `CompanyManagementController.get` |
| `updateCompanyProfile` | PUT | `/api/companies/{companyId}` | `companies` | `core` | `CompanyManagementController.update` |
| `getVerificationStatus` | GET | `/api/companies/{companyId}/verification` | `companies` | `core` | `CompanyVerificationController.status`|
| `getDepartments` | GET | `/api/companies/{companyId}/departments` | `companies` | `core` | `DepartmentController.list` |
| `getTeamMembers` | GET | `/api/companies/{companyId}/members` | `companies` | `core` | `CompanyWorkProfileController.members` |

### 2.5 Billing & Subscription Adapter (`billing.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Target Service Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `getCurrentSubscription`| GET | `/api/v1/subscriptions/current` | `subscriptions-v1`| `billing` | `BillingController.getCurrentSubscription` |
| `getSubscriptionHistory`| GET | `/api/v1/subscriptions/history` | `subscriptions-v1`| `billing` | `BillingController.getHistory` |
| `getSubscriptionUsage` | GET | `/api/v1/subscriptions/usage` | `subscriptions-v1`| `billing` | `BillingController.getUsage` |
| `getAvailablePlans` | GET | `/api/v1/subscriptions/plans` | `subscriptions-v1`| `billing` | `BillingController.getPlans` |
| `getAvailablePlans` (alt)| GET | `/api/super-admin/billing/plans` | `superadmin` | `core` | Monolith Fallback |

### 2.6 Analytics Adapter (`analytics.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `getCompanyDashboard` | GET | `/api/v1/analytics/company/dashboard` | `analytics-v1` | `core` | `CompanyAnalyticsController.dashboard` |
| `exportCompanyReport` | GET | `/api/v1/analytics/company/reports/export` | `analytics-v1` | `core` | `ReportExportController.export` |
| `getSuperAdminDashboard`| GET | `/api/v1/analytics/superadmin/dashboard` | `analytics-v1` | `core` | `SuperAdminAnalyticsController.dashboard`|

### 2.7 Administration Adapter (`admin.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `getDashboardMetrics` | GET | `/api/super-admin/dashboard` | `superadmin` | `core` | `SuperAdminDashboardController.metrics` |
| `getVerifications` | GET | `/api/super-admin/verifications` | `superadmin` | `core` | `VerificationAdminController.list` |
| `getVerificationDetails`| GET | `/api/super-admin/verifications/{id}` | `superadmin` | `core` | `VerificationAdminController.details` |
| `processVerificationAction`| POST | `/api/super-admin/verifications/{id}/action` | `superadmin` | `core` | `VerificationAdminController.action` |
| `getSystemHealth` | GET | `/api/super-admin/system-health/overview`| `superadmin` | `core` | `SystemHealthController.overview` |
| `getAuditLogs` | GET | `/api/v1/superadmin/audit` | `superadmin-v1` | `core` | `SuperAdminAuditController.logs` |

### 2.8 Integrations & Webhooks Adapter (`integrations.adapter.js`)
| Method Name | HTTP Method | Client Path | Gateway Route ID | Backend Target | Monolith Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `getWebhookEndpoints` | GET | `/api/v1/webhooks/endpoints` | `webhooks-v1` | `core` | `WebhookController.list` |
| `createWebhookEndpoint` | POST | `/api/v1/webhooks/endpoints` | `webhooks-v1` | `core` | `WebhookController.create` |
| `updateWebhookEndpoint` | PUT | `/api/v1/webhooks/endpoints/{id}` | `webhooks-v1` | `core` | `WebhookController.update` |
| `deleteWebhookEndpoint` | DELETE | `/api/v1/webhooks/endpoints/{id}` | `webhooks-v1` | `core` | `WebhookController.delete` |
| `getWebhookDeliveries` | GET | `/api/v1/webhooks/deliveries` | `webhooks-v1` | `core` | `WebhookDeliveryController.list` |
| `replayWebhookDelivery` | POST | `/api/v1/webhooks/recovery/replay/{id}` | `webhooks-v1` | `core` | `WebhookRecoveryController.replay` |
| `getIntegrationCatalog` | GET | `/api/v1/integrations/catalog` | `integrations-v1` | `core` | `IntegrationCatalogController.catalog` |
