# KAFKA TOPIC REGISTRY

## Module 20: Authoritative Domain Topic Catalog & Ownership

---

## 1. Governed Topic Specifications

### 1.1 Job & Dynamic Form Topics
* **`hyrrapp.jobs.lifecycle.v1`**
  - **Owner:** `JobDomain` (`hyrrapp-job-service`)
  - **Events:** `job.created`, `job.published`, `job.closed`
  - **Consumers:** `hyrrapp-application-service`, `hyrrapp-notification-service`, `hyrrapp-billing-service`
  - **Partition Key:** `jobId`
  - **Partitions:** 3 | **Replication:** 3 (prod) / 1 (dev) | **Min ISR:** 2 (prod) / 1 (dev)
  - **Retention:** 7 Days | **Cleanup:** `delete`
  - **Failure Topics:** `hyrrapp.jobs.lifecycle.v1.retry`, `hyrrapp.jobs.lifecycle.v1.dlq`

* **`hyrrapp.jobs.forms.v1`**
  - **Owner:** `JobDomain` (`hyrrapp-job-service`)
  - **Events:** `job.form.version.published`
  - **Consumers:** `hyrrapp-application-service`
  - **Partition Key:** `formId`
  - **Retention:** 7 Days | **Cleanup:** `delete`
  - **Failure Topics:** `hyrrapp.jobs.forms.v1.retry`, `hyrrapp.jobs.forms.v1.dlq`

### 1.2 Application & Pipeline Topics
* **`hyrrapp.application.pipeline.v1`**
  - **Owner:** `ApplicationDomain` (`hyrrapp-application-service`)
  - **Events:** `application.submitted`, `application.stage.changed`, `application.withdrawn`
  - **Consumers:** `hyrrapp-notification-service`, `hyrrapp-interview-service`
  - **Partition Key:** `applicationId`
  - **Retention:** 7 Days | **Cleanup:** `delete`
  - **Failure Topics:** `hyrrapp.application.pipeline.v1.retry`, `hyrrapp.application.pipeline.v1.dlq`

### 1.3 Interview & Scheduling Topics
* **`hyrrapp.interview.lifecycle.v1`**
  - **Owner:** `InterviewDomain` (`hyrrapp-interview-service`)
  - **Events:** `interview.scheduled`, `interview.rescheduled`, `interview.feedback.submitted`
  - **Consumers:** `hyrrapp-application-service`, `hyrrapp-notification-service`
  - **Partition Key:** `interviewId`
  - **Retention:** 7 Days | **Cleanup:** `delete`
  - **Failure Topics:** `hyrrapp.interview.lifecycle.v1.retry`, `hyrrapp.interview.lifecycle.v1.dlq`

### 1.4 Company & Tenancy Topics
* **`hyrrapp.company.lifecycle.v1`**
  - **Owner:** `CompanyDomain` (`hyrrapp-company-service`)
  - **Events:** `company.created`, `company.verified`
  - **Consumers:** `hyrrapp-billing-service`, `hyrrapp-job-service`
  - **Partition Key:** `companyId`
  - **Retention:** 7 Days | **Cleanup:** `delete`

* **`hyrrapp.company.members.v1`**
  - **Owner:** `CompanyDomain` (`hyrrapp-company-service`)
  - **Events:** `company.member.invited`
  - **Consumers:** `hyrrapp-notification-service`
  - **Partition Key:** `companyId`
  - **Retention:** 7 Days | **Cleanup:** `delete`

### 1.5 Identity & Profile Topics
* **`hyrrapp.identity.lifecycle.v1`**
  - **Owner:** `IdentityDomain` (`hyrrapp-identity-service`)
  - **Events:** `user.registered`, `user.email.verified`
  - **Consumers:** `hyrrapp-notification-service`, `hyrrapp-company-service`
  - **Partition Key:** `userId`
  - **Retention:** 7 Days | **Cleanup:** `delete`

### 1.6 Billing & Entitlement Topics
* **`hyrrapp.billing.lifecycle.v1`**
  - **Owner:** `BillingDomain` (`hyrrapp-billing-service`)
  - **Events:** `subscription.created`, `subscription.activated`, `subscription.cancelled`, `invoice.payment.succeeded`
  - **Consumers:** `hyrrapp-company-service`, `hyrrapp-job-service`
  - **Partition Key:** `subscriptionId`
  - **Retention:** 7 Days | **Cleanup:** `delete`\n