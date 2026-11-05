package com.hyrrapp.common.kafka;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Authoritative Canonical Topic Registry for HirrApp Microservices Event Platform.
 * Grounded in Module 03 (EVENT_CONTRACT_REGISTRY.md) and Module 19 Outbox Relay.
 */
@Component
public class KafkaTopicRegistry {

    public static final Pattern TOPIC_NAME_PATTERN =
            Pattern.compile("^hyrrapp\\.[a-z0-9-]+\\.[a-z0-9-]+\\.v\\d+(\\.(retry|dlq))?$");

    public static final long DEFAULT_RETENTION_MS = 604_800_000L; // 7 days
    public static final long DEAD_LETTER_RETENTION_MS = 2_592_000_000L; // 30 days
    public static final int DEFAULT_PARTITIONS = 3;
    public static final int PROD_REPLICATION_FACTOR = 3;
    public static final int PROD_MIN_IN_SYNC_REPLICAS = 2;

    private final Map<String, KafkaTopicDescriptor> descriptorsByTopic = new LinkedHashMap<>();
    private final Map<String, String> eventTypeToTopic = new HashMap<>();

    public KafkaTopicRegistry() {
        registerDomainTopics();
    }

    private void registerDomainTopics() {
        // 1. Jobs Lifecycle
        registerTopic(
                "hyrrapp.jobs.lifecycle.v1",
                "JobDomain",
                "hyrrapp-job-service",
                List.of("hyrrapp-application-service", "hyrrapp-notification-service", "hyrrapp-billing-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "jobId",
                List.of("job.created", "job.published", "job.closed", "job_posting_created", "job_posting_published", "job_posting_closed")
        );

        // 2. Job Forms & Versions
        registerTopic(
                "hyrrapp.jobs.forms.v1",
                "JobDomain",
                "hyrrapp-job-service",
                List.of("hyrrapp-application-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "formId",
                List.of("job.form.version.published")
        );

        // 3. Application Pipeline
        registerTopic(
                "hyrrapp.application.pipeline.v1",
                "ApplicationDomain",
                "hyrrapp-application-service",
                List.of("hyrrapp-notification-service", "hyrrapp-interview-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "applicationId",
                List.of("application.submitted", "application.stage.changed", "application.withdrawn",
                        "job_application.submitted", "job_application.status_changed", "job_application.withdrawn")
        );

        // 4. Interview Lifecycle
        registerTopic(
                "hyrrapp.interview.lifecycle.v1",
                "InterviewDomain",
                "hyrrapp-interview-service",
                List.of("hyrrapp-application-service", "hyrrapp-notification-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "interviewId",
                List.of("interview.scheduled", "interview.rescheduled", "interview.feedback.submitted")
        );

        // 5. Company Tenancy
        registerTopic(
                "hyrrapp.company.lifecycle.v1",
                "CompanyDomain",
                "hyrrapp-company-service",
                List.of("hyrrapp-billing-service", "hyrrapp-job-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "companyId",
                List.of("company.created", "company.verified")
        );

        // 6. Company Members
        registerTopic(
                "hyrrapp.company.members.v1",
                "CompanyDomain",
                "hyrrapp-company-service",
                List.of("hyrrapp-notification-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "companyId",
                List.of("company.member.invited")
        );

        // 7. Identity & Profile
        registerTopic(
                "hyrrapp.identity.lifecycle.v1",
                "IdentityDomain",
                "hyrrapp-identity-service",
                List.of("hyrrapp-notification-service", "hyrrapp-company-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "userId",
                List.of("user.registered", "user.email.verified")
        );

        // 8. Billing & Entitlements
        registerTopic(
                "hyrrapp.billing.lifecycle.v1",
                "BillingDomain",
                "hyrrapp-billing-service",
                List.of("hyrrapp-company-service", "hyrrapp-job-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "subscriptionId",
                List.of("subscription.created", "subscription.activated", "subscription.cancelled", "invoice.payment.succeeded")
        );

        // 9. Calendar Sync & Interview Availability (Module 33)
        registerTopic(
                "hyrrapp.calendar.sync.v1",
                "CalendarDomain",
                "hyrrapp-calendar-service",
                List.of("hyrrapp-interview-service", "hyrrapp-notification-service"),
                DEFAULT_PARTITIONS, PROD_REPLICATION_FACTOR, PROD_MIN_IN_SYNC_REPLICAS,
                DEFAULT_RETENTION_MS, "delete", "interviewId",
                List.of("interview.calendar.sync.requested", "interview.calendar.sync.completed",
                        "interview.calendar.sync.failed", "interview.availability.changed",
                        "calendar_event_created", "calendar_event_updated", "calendar_event_rescheduled",
                        "calendar_event_cancelled", "calendar_event_deleted",
                        "calendar_participant_added", "calendar_participant_removed",
                        "calendar_invitation_accepted", "calendar_invitation_declined",
                        "calendar_reminder_due", "calendar_followup_due",
                        "calendar_sync_failed", "calendar_sync_conflict_detected")
        );
    }

    private void registerTopic(String topicName,
                               String domain,
                               String producer,
                               List<String> consumers,
                               int partitions,
                               int replicationFactor,
                               int minIsr,
                               long retentionMs,
                               String cleanupPolicy,
                               String partitionKey,
                               List<String> eventTypes) {
        validateTopicNaming(topicName);

        String retryTopic = topicName + ".retry";
        String dlqTopic = topicName + ".dlq";

        KafkaTopicDescriptor descriptor = new KafkaTopicDescriptor(
                topicName, domain, producer, consumers,
                partitions, replicationFactor, minIsr,
                retentionMs, cleanupPolicy, partitionKey,
                eventTypes, retryTopic, dlqTopic
        );
        descriptorsByTopic.put(topicName, descriptor);

        // Also register paired retry topic
        descriptorsByTopic.put(retryTopic, new KafkaTopicDescriptor(
                retryTopic, domain, producer, consumers,
                partitions, replicationFactor, minIsr,
                retentionMs, cleanupPolicy, partitionKey,
                List.of(), null, null
        ));

        // Also register paired dead-letter topic
        descriptorsByTopic.put(dlqTopic, new KafkaTopicDescriptor(
                dlqTopic, domain, producer, List.of("hyrrapp-governance-service"),
                partitions, replicationFactor, minIsr,
                DEAD_LETTER_RETENTION_MS, cleanupPolicy, partitionKey,
                List.of(), null, null
        ));

        for (String evt : eventTypes) {
            eventTypeToTopic.put(evt.toLowerCase().trim(), topicName);
        }
    }

    /**
     * Validates that topic name complies with canonical naming standard: hyrrapp.<domain>.<purpose>.v<ver>[.(retry|dlq)]
     */
    public boolean validateTopicNaming(String topicName) {
        if (topicName == null || !TOPIC_NAME_PATTERN.matcher(topicName).matches()) {
            throw new IllegalArgumentException(
                    "Invalid topic name format: '" + topicName + "'. Expected pattern: hyrrapp.<domain>.<purpose>.v<version>[.(retry|dlq)]"
            );
        }
        return true;
    }

    public Optional<KafkaTopicDescriptor> getDescriptor(String topicName) {
        return Optional.ofNullable(descriptorsByTopic.get(topicName));
    }

    public String resolveTopicForEventType(String eventType) {
        if (eventType == null) return null;
        return eventTypeToTopic.get(eventType.toLowerCase().trim());
    }

    public List<KafkaTopicDescriptor> getAllDescriptors() {
        return List.copyOf(descriptorsByTopic.values());
    }

    public Set<String> getAllTopicNames() {
        return Set.copyOf(descriptorsByTopic.keySet());
    }

    public boolean isRegistered(String topicName) {
        return descriptorsByTopic.containsKey(topicName);
    }

    /**
     * Resolves the paired Dead Letter Queue (.dlq) topic for a given primary topic.
     */
    public static String resolveDlqTopic(String topicName) {
        if (topicName == null || topicName.isBlank()) {
            return "hyrrapp.audit.event.v1.dlq";
        }
        if (topicName.endsWith(".dlq")) {
            return topicName;
        }
        if (topicName.endsWith(".retry")) {
            return topicName.substring(0, topicName.length() - 6) + ".dlq";
        }
        return topicName + ".dlq";
    }

    /**
     * Resolves the paired Retry Queue (.retry) topic for a given primary topic.
     */
    public static String resolveRetryTopic(String topicName) {
        if (topicName == null || topicName.isBlank()) {
            return "hyrrapp.audit.event.v1.retry";
        }
        if (topicName.endsWith(".retry")) {
            return topicName;
        }
        if (topicName.endsWith(".dlq")) {
            return topicName.substring(0, topicName.length() - 4) + ".retry";
        }
        return topicName + ".retry";
    }
}
