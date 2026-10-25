package com.hyrrapp.common.event.catalog;

import com.hyrrapp.common.event.catalog.payload.*;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative Canonical Domain Event Catalog for HirrApp Microservices.
 * Grounded in Module 03, Module 18/19, Module 20 Topic Registry, and Module 21 Consumer Inbox.
 */
@Component
public class DomainEventCatalog {

    private final Map<String, DomainEventDescriptor> eventsByType = new ConcurrentHashMap<>();
    private final Map<String, DomainEventDescriptor> eventsByCode = new ConcurrentHashMap<>();

    public DomainEventCatalog() {
        registerCanonicalCatalog();
    }

    private void registerCanonicalCatalog() {
        // 1. Job Published
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-JOB-002")
                .eventName("JobPublished")
                .eventType("job.published")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-job-service")
                .consumers(List.of("hyrrapp-application-service", "hyrrapp-notification-service", "hyrrapp-billing-service"))
                .topic("hyrrapp.jobs.lifecycle.v1")
                .messageKeyPattern("jobId")
                .aggregateType("JOB")
                .payloadClass(JobPublishedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Job Domain Team")
                .description("Published when a job posting transition to ACTIVE/PUBLISHED state, binding the active form version.")
                .build());

        // 2. Job Form Version Published (Dynamic Job Form Engine boundary)
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-JOB-003")
                .eventName("JobFormVersionPublished")
                .eventType("job.form.version.published")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-job-service")
                .consumers(List.of("hyrrapp-application-service"))
                .topic("hyrrapp.jobs.forms.v1")
                .messageKeyPattern("formId")
                .aggregateType("JOB_FORM")
                .payloadClass(JobFormVersionPublishedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Dynamic Form Engine Team")
                .description("Published when a new immutable version of a custom dynamic application form is published.")
                .build());

        // 3. Application Submitted
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-APP-001")
                .eventName("ApplicationSubmitted")
                .eventType("application.submitted")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-application-service")
                .consumers(List.of("hyrrapp-notification-service", "hyrrapp-interview-service"))
                .topic("hyrrapp.application.pipeline.v1")
                .messageKeyPattern("applicationId")
                .aggregateType("APPLICATION")
                .payloadClass(ApplicationSubmittedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.CONFIDENTIAL_PII)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Application Pipeline Team")
                .description("Published when a candidate submits an application referencing an immutable formVersionId.")
                .build());

        // 4. Application Stage Changed
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-APP-002")
                .eventName("ApplicationStageChanged")
                .eventType("application.stage.changed")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-application-service")
                .consumers(List.of("hyrrapp-notification-service", "hyrrapp-interview-service"))
                .topic("hyrrapp.application.pipeline.v1")
                .messageKeyPattern("applicationId")
                .aggregateType("APPLICATION")
                .payloadClass(ApplicationStageChangedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Application Pipeline Team")
                .description("Published when an application moves through pipeline stages (e.g. SCREENING, INTERVIEW, OFFER).")
                .build());

        // 5. Interview Scheduled
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-INT-001")
                .eventName("InterviewScheduled")
                .eventType("interview.scheduled")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-interview-service")
                .consumers(List.of("hyrrapp-application-service", "hyrrapp-notification-service"))
                .topic("hyrrapp.interview.lifecycle.v1")
                .messageKeyPattern("interviewId")
                .aggregateType("INTERVIEW")
                .payloadClass(InterviewScheduledPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.CONFIDENTIAL_PII)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Interview Operations Team")
                .description("Published when an interview round is scheduled with candidate and interviewers.")
                .build());

        // 6. Company Verified
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-CMP-002")
                .eventName("CompanyVerified")
                .eventType("company.verified")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-company-service")
                .consumers(List.of("hyrrapp-billing-service", "hyrrapp-job-service"))
                .topic("hyrrapp.company.lifecycle.v1")
                .messageKeyPattern("companyId")
                .aggregateType("COMPANY")
                .payloadClass(CompanyVerifiedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Company Tenancy Team")
                .description("Published when a company workspace domain and credentials are professionally verified.")
                .build());

        // 7. Subscription Activated
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-SUB-001")
                .eventName("SubscriptionActivated")
                .eventType("subscription.activated")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-billing-service")
                .consumers(List.of("hyrrapp-company-service", "hyrrapp-job-service"))
                .topic("hyrrapp.billing.lifecycle.v1")
                .messageKeyPattern("subscriptionId")
                .aggregateType("SUBSCRIPTION")
                .payloadClass(SubscriptionActivatedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Billing & Monetization Team")
                .description("Published when payment confirmation activates a workspace subscription with quota limits.")
                .build());

        // 8. User Registered
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-USR-001")
                .eventName("UserRegistered")
                .eventType("user.registered")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-identity-service")
                .consumers(List.of("hyrrapp-notification-service", "hyrrapp-company-service"))
                .topic("hyrrapp.identity.lifecycle.v1")
                .messageKeyPattern("userId")
                .aggregateType("USER")
                .payloadClass(UserRegisteredPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.CONFIDENTIAL_PII)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Identity & Auth Team")
                .description("Published when a new user registers an account.")
                .build());

        // 9. Notification Dispatched
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-NOT-001")
                .eventName("NotificationDispatched")
                .eventType("notification.dispatched")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-notification-service")
                .consumers(List.of("hyrrapp-analytics-service"))
                .topic("hyrrapp.notifications.events.v1")
                .messageKeyPattern("notificationId")
                .aggregateType("NOTIFICATION")
                .payloadClass(NotificationDispatchedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Notification Services Team")
                .description("Published when an email/in-app notification has been successfully handed to delivery transport.")
                .build());

        // 10. Calendar & Interview Scheduling Sync Events (Module 33)
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-CAL-001")
                .eventName("InterviewCalendarSyncRequested")
                .eventType("interview.calendar.sync.requested")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-interview-service")
                .consumers(List.of("hyrrapp-calendar-service", "hyrrapp-notification-service"))
                .topic("hyrrapp.calendar.sync.v1")
                .messageKeyPattern("interviewId")
                .aggregateType("INTERVIEW_CALENDAR_SYNC")
                .payloadClass(InterviewCalendarSyncRequestedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.CONFIDENTIAL_PII)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Calendar Integration Team")
                .description("Published when an interview event requires synchronization with an external calendar provider.")
                .build());

        register(DomainEventDescriptor.builder()
                .eventCode("EVT-CAL-002")
                .eventName("InterviewCalendarSyncCompleted")
                .eventType("interview.calendar.sync.completed")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-calendar-service")
                .consumers(List.of("hyrrapp-interview-service", "hyrrapp-notification-service"))
                .topic("hyrrapp.calendar.sync.v1")
                .messageKeyPattern("interviewId")
                .aggregateType("INTERVIEW_CALENDAR_SYNC")
                .payloadClass(InterviewCalendarSyncCompletedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Calendar Integration Team")
                .description("Published when external calendar provider event synchronization successfully completes.")
                .build());

        register(DomainEventDescriptor.builder()
                .eventCode("EVT-CAL-003")
                .eventName("InterviewCalendarSyncFailed")
                .eventType("interview.calendar.sync.failed")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-calendar-service")
                .consumers(List.of("hyrrapp-interview-service", "hyrrapp-notification-service"))
                .topic("hyrrapp.calendar.sync.v1")
                .messageKeyPattern("interviewId")
                .aggregateType("INTERVIEW_CALENDAR_SYNC")
                .payloadClass(InterviewCalendarSyncFailedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Calendar Integration Team")
                .description("Published when external calendar provider event synchronization encounters a failure or outage.")
                .build());

        register(DomainEventDescriptor.builder()
                .eventCode("EVT-CAL-004")
                .eventName("InterviewAvailabilityChanged")
                .eventType("interview.availability.changed")
                .schemaVersion("1.0.0")
                .producer("hyrrapp-calendar-service")
                .consumers(List.of("hyrrapp-interview-service"))
                .topic("hyrrapp.calendar.sync.v1")
                .messageKeyPattern("userId")
                .aggregateType("INTERVIEWER_AVAILABILITY")
                .payloadClass(InterviewAvailabilityChangedPayload.class)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.IMPLEMENTED_PUBLISHED)
                .owner("Calendar Integration Team")
                .description("Published when interviewer availability, working hours, or slot reservations change.")
                .build());

        // 11. Deprecated Legacy Aliases (Maintained for backward-compatible routing during migration)
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-LEG-001")
                .eventName("LegacyJobPostingPublished")
                .eventType("job_posting_published")
                .schemaVersion("0.9.0")
                .producer("hyrrapp-job-service")
                .consumers(List.of("hyrrapp-notification-service"))
                .topic("hyrrapp.jobs.lifecycle.v1")
                .messageKeyPattern("jobId")
                .aggregateType("JOB")
                .payloadClass(JobPublishedPayload.class)
                .compatibilityPolicy("DEPRECATED_MIGRATE_TO_V1")
                .dataSensitivity(DataSensitivity.INTERNAL)
                .retentionPolicy("TRANSACTIONAL_7_DAYS")
                .status(EventContractStatus.DEPRECATED)
                .owner("Job Domain Team")
                .description("Deprecated legacy snake_case event type. Canonical replacement: job.published.")
                .build());

        // 11. Planned Events (Explicitly labeled PLANNED without claiming implementation)
        register(DomainEventDescriptor.builder()
                .eventCode("EVT-PLN-001")
                .eventName("SearchIndexUpdated")
                .eventType("search.index.updated")
                .schemaVersion("0.1.0")
                .producer("hyrrapp-search-service")
                .consumers(List.of("hyrrapp-analytics-service"))
                .topic("hyrrapp.search.indexing.v1")
                .messageKeyPattern("documentId")
                .aggregateType("SEARCH_DOCUMENT")
                .payloadClass(null)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.PUBLIC)
                .retentionPolicy("EPHEMERAL_1_DAY")
                .status(EventContractStatus.PLANNED)
                .owner("Search & Discovery Team")
                .description("Planned domain event for Elasticsearch / Opensearch incremental sync.")
                .build());

        register(DomainEventDescriptor.builder()
                .eventCode("EVT-PLN-002")
                .eventName("AnalyticsMetricRecorded")
                .eventType("analytics.metric.recorded")
                .schemaVersion("0.1.0")
                .producer("hyrrapp-analytics-service")
                .consumers(List.of())
                .topic("hyrrapp.analytics.events.v1")
                .messageKeyPattern("metricKey")
                .aggregateType("METRIC")
                .payloadClass(null)
                .compatibilityPolicy("BACKWARD_ADDITIVE")
                .dataSensitivity(DataSensitivity.ANONYMIZED)
                .retentionPolicy("AUDIT_30_DAYS")
                .status(EventContractStatus.PLANNED)
                .owner("Data & Analytics Team")
                .description("Planned telemetry event for candidate journey metric aggregation.")
                .build());
    }

    public void register(DomainEventDescriptor descriptor) {
        eventsByType.put(descriptor.getEventType(), descriptor);
        eventsByCode.put(descriptor.getEventCode(), descriptor);
    }

    public Optional<DomainEventDescriptor> findByEventType(String eventType) {
        if (eventType == null) return Optional.empty();
        return Optional.ofNullable(eventsByType.get(eventType.trim()));
    }

    public Optional<DomainEventDescriptor> findByEventCode(String eventCode) {
        if (eventCode == null) return Optional.empty();
        return Optional.ofNullable(eventsByCode.get(eventCode.trim()));
    }

    public Collection<DomainEventDescriptor> getAllDescriptors() {
        return Collections.unmodifiableCollection(eventsByType.values());
    }

    public List<DomainEventDescriptor> getImplementedEvents() {
        return eventsByType.values().stream()
                .filter(d -> d.getStatus() == EventContractStatus.IMPLEMENTED_PUBLISHED ||
                             d.getStatus() == EventContractStatus.IMPLEMENTED_UNPUBLISHED ||
                             d.getStatus() == EventContractStatus.CONSUMED_ONLY)
                .toList();
    }

    public List<DomainEventDescriptor> getPlannedEvents() {
        return eventsByType.values().stream()
                .filter(d -> d.getStatus() == EventContractStatus.PLANNED)
                .toList();
    }

    public List<DomainEventDescriptor> getDeprecatedEvents() {
        return eventsByType.values().stream()
                .filter(d -> d.getStatus() == EventContractStatus.DEPRECATED)
                .toList();
    }

    public int totalEventsCount() {
        return eventsByType.size();
    }
}
