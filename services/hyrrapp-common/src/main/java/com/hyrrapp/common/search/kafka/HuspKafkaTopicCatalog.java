package com.hyrrapp.common.search.kafka;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Canonical topic catalog and governance definitions for Hirr Unified Search Platform (HUSP).
 * <p>
 * Enforces predictable topic naming conventions, explicit domain ownership,
 * standard partition counts, and dead-letter topic (DLT) routing.
 */
public final class HuspKafkaTopicCatalog {

    private HuspKafkaTopicCatalog() {
        // utility class
    }

    // Main search event topics (Versioned, snake_case/dot notation)
    public static final String TOPIC_JOBS = "husp.events.jobs.v1";
    public static final String TOPIC_JOBS_DLT = "husp.events.jobs.v1.dlt";

    public static final String TOPIC_CANDIDATES = "husp.events.candidates.v1";
    public static final String TOPIC_CANDIDATES_DLT = "husp.events.candidates.v1.dlt";

    public static final String TOPIC_COMPANIES = "husp.events.companies.v1";
    public static final String TOPIC_COMPANIES_DLT = "husp.events.companies.v1.dlt";

    public static final String TOPIC_CONTENT = "husp.events.content.v1";
    public static final String TOPIC_CONTENT_DLT = "husp.events.content.v1.dlt";

    // Standard header keys for tracing and tenant safety
    public static final String HEADER_EVENT_ID = "X-Event-ID";
    public static final String HEADER_TENANT_ID = "X-Tenant-ID";
    public static final String HEADER_AGGREGATE_TYPE = "X-Aggregate-Type";
    public static final String HEADER_AGGREGATE_ID = "X-Aggregate-ID";
    public static final String HEADER_AGGREGATE_VERSION = "X-Aggregate-Version";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";
    public static final String HEADER_SCHEMA_VERSION = "X-Schema-Version";

    /**
     * Metadata descriptor for a governed search topic.
     */
    public record TopicMetadata(
            String topicName,
            String dltTopicName,
            String aggregateType,
            int defaultPartitions,
            short defaultReplicationFactor,
            String description
    ) {}

    private static final Map<String, TopicMetadata> TOPIC_REGISTRY;

    static {
        Map<String, TopicMetadata> map = new LinkedHashMap<>();

        map.put(TOPIC_JOBS, new TopicMetadata(
                TOPIC_JOBS,
                TOPIC_JOBS_DLT,
                "JOB_POSTING",
                3,
                (short) 1,
                "Job requisitions, postings, and lifecycle changes for HUSP Job Index"
        ));

        map.put(TOPIC_CANDIDATES, new TopicMetadata(
                TOPIC_CANDIDATES,
                TOPIC_CANDIDATES_DLT,
                "CANDIDATE",
                3,
                (short) 1,
                "Candidate profiles, skills, and status changes for HUSP Candidate Index"
        ));

        map.put(TOPIC_COMPANIES, new TopicMetadata(
                TOPIC_COMPANIES,
                TOPIC_COMPANIES_DLT,
                "COMPANY",
                2,
                (short) 1,
                "Company profiles, locations, and org structures for HUSP Company Index"
        ));

        map.put(TOPIC_CONTENT, new TopicMetadata(
                TOPIC_CONTENT,
                TOPIC_CONTENT_DLT,
                "RECRUITMENT_CONTENT",
                2,
                (short) 1,
                "Templates, feedback forms, and recruitment artifacts for HUSP Content Index"
        ));

        TOPIC_REGISTRY = Collections.unmodifiableMap(map);
    }

    /**
     * Retrieves topic metadata for a given topic name.
     */
    public static TopicMetadata getMetadata(String topicName) {
        return TOPIC_REGISTRY.get(topicName);
    }

    /**
     * Retrieves all registered main search topic names.
     */
    public static Set<String> getAllTopicNames() {
        return TOPIC_REGISTRY.keySet();
    }

    /**
     * Resolves the target topic name for an aggregate type.
     */
    public static String resolveTopicForAggregate(String aggregateType) {
        if (aggregateType == null || aggregateType.isBlank()) {
            throw new IllegalArgumentException("Aggregate type cannot be null or blank");
        }
        return switch (aggregateType.toUpperCase()) {
            case "JOB", "JOB_POSTING", "JOB_REQUISITION" -> TOPIC_JOBS;
            case "CANDIDATE", "PEOPLE", "APPLICANT" -> TOPIC_CANDIDATES;
            case "COMPANY", "ORGANIZATION" -> TOPIC_COMPANIES;
            case "RECRUITMENT_CONTENT", "CONTENT", "DOCUMENT" -> TOPIC_CONTENT;
            default -> throw new IllegalArgumentException("Unsupported aggregate type for HUSP Kafka topic: " + aggregateType);
        };
    }

    /**
     * Validates whether a topic name conforms to HUSP topic governance conventions.
     */
    public static boolean isValidTopicName(String topicName) {
        if (topicName == null || topicName.isBlank()) {
            return false;
        }
        return topicName.matches("^husp\\.events\\.[a-z0-9_-]+\\.v[0-9]+(\\.dlt)?$");
    }
}

