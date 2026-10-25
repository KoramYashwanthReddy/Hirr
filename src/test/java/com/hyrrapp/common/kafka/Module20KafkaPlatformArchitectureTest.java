package com.hyrrapp.common.kafka;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 20 Architectural Verification Suite:
 * Validates Apache Kafka Platform Configuration, Topic Registry, Naming Governance,
 * Producer/Consumer Durability Defaults, Provisioning Plans, and Database Safety.
 */
@DisplayName("Module 20: Kafka Platform & Topic Governance Architecture Test")
public class Module20KafkaPlatformArchitectureTest {

    private KafkaTopicRegistry topicRegistry;
    private KafkaPlatformProperties properties;
    private KafkaTopicProvisioner provisioner;
    private KafkaPlatformHealthIndicator healthIndicator;

    @BeforeEach
    void setUp() {
        topicRegistry = new KafkaTopicRegistry();
        properties = new KafkaPlatformProperties();
        provisioner = new KafkaTopicProvisioner(topicRegistry, properties);
        healthIndicator = new KafkaPlatformHealthIndicator(properties, topicRegistry);
    }

    @Nested
    @DisplayName("1. Topic Governance & Naming Convention Tests")
    class TopicGovernanceTests {

        @Test
        @DisplayName("All registered topics adhere to canonical naming standard: hyrrapp.<domain>.<purpose>.v<ver>[.(retry|dlq)]")
        void testCanonicalTopicNaming() {
            Set<String> topics = topicRegistry.getAllTopicNames();
            assertFalse(topics.isEmpty(), "Topic registry must not be empty");

            for (String topic : topics) {
                assertTrue(KafkaTopicRegistry.TOPIC_NAME_PATTERN.matcher(topic).matches(),
                        "Topic does not match canonical naming regex: " + topic);
            }
        }

        @Test
        @DisplayName("Invalid topic names are rejected with clear IllegalArgumentException")
        void testInvalidTopicNamingRejected() {
            assertThrows(IllegalArgumentException.class, () -> topicRegistry.validateTopicNaming("invalid_topic_name"));
            assertThrows(IllegalArgumentException.class, () -> topicRegistry.validateTopicNaming("HyrrApp.Jobs.V1"));
            assertThrows(IllegalArgumentException.class, () -> topicRegistry.validateTopicNaming("hyrrapp.jobs.noversion"));
            assertThrows(IllegalArgumentException.class, () -> topicRegistry.validateTopicNaming("hyrrapp..double.dot.v1"));
            assertThrows(IllegalArgumentException.class, () -> topicRegistry.validateTopicNaming(null));
        }

        @Test
        @DisplayName("Primary domain topics define non-empty partition keys for deterministic aggregate ordering")
        void testPartitionKeyDefined() {
            for (KafkaTopicDescriptor descriptor : topicRegistry.getAllDescriptors()) {
                if (!descriptor.topicName().endsWith(".retry") && !descriptor.topicName().endsWith(".dlq")) {
                    assertNotNull(descriptor.partitionKey(),
                            "Primary domain topic must define a partition key: " + descriptor.topicName());
                    assertFalse(descriptor.partitionKey().isBlank(),
                            "Partition key must not be blank for: " + descriptor.topicName());
                }
            }
        }

        @Test
        @DisplayName("Primary domain topics have paired .retry and .dlq failure topics registered")
        void testPairedFailureTopicsExist() {
            for (KafkaTopicDescriptor descriptor : topicRegistry.getAllDescriptors()) {
                if (!descriptor.topicName().endsWith(".retry") && !descriptor.topicName().endsWith(".dlq")) {
                    assertTrue(topicRegistry.isRegistered(descriptor.retryTopicName()),
                            "Missing paired retry topic: " + descriptor.retryTopicName());
                    assertTrue(topicRegistry.isRegistered(descriptor.deadLetterTopicName()),
                            "Missing paired DLQ topic: " + descriptor.deadLetterTopicName());
                }
            }
        }

        @Test
        @DisplayName("Event types resolve to correct canonical topic names")
        void testEventTypeResolution() {
            assertEquals("hyrrapp.jobs.lifecycle.v1", topicRegistry.resolveTopicForEventType("job.published"));
            assertEquals("hyrrapp.jobs.forms.v1", topicRegistry.resolveTopicForEventType("job.form.version.published"));
            assertEquals("hyrrapp.application.pipeline.v1", topicRegistry.resolveTopicForEventType("application.submitted"));
            assertEquals("hyrrapp.interview.lifecycle.v1", topicRegistry.resolveTopicForEventType("interview.scheduled"));
            assertEquals("hyrrapp.company.lifecycle.v1", topicRegistry.resolveTopicForEventType("company.created"));
            assertEquals("hyrrapp.identity.lifecycle.v1", topicRegistry.resolveTopicForEventType("user.registered"));
            assertEquals("hyrrapp.billing.lifecycle.v1", topicRegistry.resolveTopicForEventType("subscription.activated"));
        }
    }

    @Nested
    @DisplayName("2. Producer & Consumer Configuration Standards Tests")
    class ProducerConsumerConfigTests {

        @Test
        @DisplayName("Producer configuration enforces Tier-1 enterprise reliability defaults (acks=all, idempotence=true)")
        void testProducerConfigurationDefaults() {
            Map<String, Object> producerProps = properties.buildProducerProperties();

            assertEquals("all", producerProps.get("acks"), "Producer acks must be 'all'");
            assertEquals(true, producerProps.get("enable.idempotence"), "Producer idempotence must be enabled");
            assertEquals(10, producerProps.get("retries"), "Producer retries must be >= 10");
            assertEquals(5, producerProps.get("max.in.flight.requests.per.connection"), "In-flight requests must be 5 for idempotent ordering");
            assertEquals(120_000, producerProps.get("delivery.timeout.ms"), "Delivery timeout must be 120s");
            assertEquals(30_000, producerProps.get("request.timeout.ms"), "Request timeout must be 30s");
            assertEquals("snappy", producerProps.get("compression.type"), "Compression codec must be snappy");
            assertEquals(32_768, producerProps.get("batch.size"), "Batch size must be 32KB");
        }

        @Test
        @DisplayName("Consumer configuration enforces at-least-once reliability defaults (auto.commit=false)")
        void testConsumerConfigurationDefaults() {
            Map<String, Object> consumerProps = properties.buildConsumerProperties("hyrrapp-application-consumer-group");

            assertEquals(false, consumerProps.get("enable.auto.commit"), "Consumer auto-commit must be disabled for at-least-once");
            assertEquals("earliest", consumerProps.get("auto.offset.reset"), "Offset reset must be earliest to prevent event loss");
            assertEquals("hyrrapp-application-consumer-group", consumerProps.get("group.id"));
            assertEquals(100, consumerProps.get("max.poll.records"));
            assertEquals(300_000, consumerProps.get("max.poll.interval.ms"));
        }

        @Test
        @DisplayName("Consumer builder rejects null or blank consumer group IDs")
        void testConsumerRejectsBlankGroupId() {
            assertThrows(IllegalArgumentException.class, () -> properties.buildConsumerProperties(null));
            assertThrows(IllegalArgumentException.class, () -> properties.buildConsumerProperties("   "));
        }

        @Test
        @DisplayName("Security & credential protection: toString() masks sensitive secrets")
        void testCredentialMaskingInLogs() {
            properties.setSaslJaasConfig("org.apache.kafka.common.security.scram.ScramLoginModule required username=\"hyrrapp\" password=\"SUPER_SECRET_KEY\";");
            String logString = properties.toString();

            assertFalse(logString.contains("SUPER_SECRET_KEY"), "toString() must NOT contain plain passwords");
            assertTrue(logString.contains("[REDACTED]"), "toString() must mask credentials as [REDACTED]");
        }
    }

    @Nested
    @DisplayName("3. Topic Provisioning & Durability Plan Tests")
    class TopicProvisioningTests {

        @Test
        @DisplayName("Registry integrity verification passes all ownership and contract rules")
        void testRegistryIntegrity() {
            assertTrue(provisioner.validateRegistryIntegrity(), "Registry integrity must be valid");
        }

        @Test
        @DisplayName("Production provisioning plan specifies replication=3 and min.insync.replicas=2")
        void testProductionProvisioningPlan() {
            List<TopicProvisioningPlan> plans = provisioner.buildProvisioningPlans(false);
            assertFalse(plans.isEmpty());

            for (TopicProvisioningPlan plan : plans) {
                assertEquals(3, plan.replicationFactor(), "Production replication factor must be 3");
                assertEquals("2", plan.topicConfigs().get("min.insync.replicas"), "Production min.insync.replicas must be 2");
                assertEquals("delete", plan.topicConfigs().get("cleanup.policy"));

                if (plan.topicName().endsWith(".dlq")) {
                    assertEquals(String.valueOf(KafkaTopicRegistry.DEAD_LETTER_RETENTION_MS),
                            plan.topicConfigs().get("retention.ms"), "DLQ topics must retain for 30 days");
                } else {
                    assertEquals(String.valueOf(KafkaTopicRegistry.DEFAULT_RETENTION_MS),
                            plan.topicConfigs().get("retention.ms"), "Domain topics must retain for 7 days");
                }
            }
        }

        @Test
        @DisplayName("Single-broker development plan safely scales down replication to 1 and min.insync.replicas to 1")
        void testSingleBrokerDevelopmentPlan() {
            List<TopicProvisioningPlan> devPlans = provisioner.buildProvisioningPlans(true);
            assertFalse(devPlans.isEmpty());

            for (TopicProvisioningPlan plan : devPlans) {
                assertEquals(1, plan.replicationFactor(), "Dev replication factor must be 1");
                assertEquals("1", plan.topicConfigs().get("min.insync.replicas"), "Dev min.insync.replicas must be 1");
            }
        }
    }

    @Nested
    @DisplayName("4. Platform Health & Actuator Tests")
    class HealthIndicatorTests {

        @Test
        @DisplayName("KafkaPlatformHealthIndicator reports UP with platform and governance details")
        void testHealthIndicatorStatus() {
            Health health = healthIndicator.health();

            assertEquals(Status.UP, health.getStatus(), "Health status must be UP");
            assertEquals("localhost:9092", health.getDetails().get("bootstrapServers"));
            assertEquals("all", health.getDetails().get("producerAcks"));
            assertEquals(true, health.getDetails().get("producerIdempotence"));
            assertEquals(false, health.getDetails().get("consumerAutoCommit"));
            assertTrue((Integer) health.getDetails().get("governedTopicsCount") >= 24,
                    "Must report at least 24 governed topics (8 primary + 8 retry + 8 dlq)");
        }
    }

    @Nested
    @DisplayName("5. Database Port 5432 Safety Gate Tests")
    class SafetyGateTests {

        @Test
        @DisplayName("Database safety gate confirms Kafka tests never access host PostgreSQL port 5432")
        void testHostPort5432SafetyGate() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp"));
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:h2:mem:testdb;MODE=PostgreSQL"));
        }
    }
}
