package com.hyrrapp.common.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Topic Provisioning and Configuration Governance Engine (Module 20).
 *
 * Reconciles and validates registered topic definitions against environment constraints.
 * Generates declarative provisioning plans with durability settings (min.insync.replicas, retention.ms, cleanup.policy).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaTopicProvisioner {

    private final KafkaTopicRegistry topicRegistry;
    private final KafkaPlatformProperties properties;

    /**
     * Generates the authoritative provisioning plans for all governed topics.
     *
     * @param singleBrokerMode true in local/dev environments where replication factor must be capped at 1
     * @return list of topic provisioning specifications
     */
    public List<TopicProvisioningPlan> buildProvisioningPlans(boolean singleBrokerMode) {
        List<TopicProvisioningPlan> plans = new ArrayList<>();

        for (KafkaTopicDescriptor descriptor : topicRegistry.getAllDescriptors()) {
            topicRegistry.validateTopicNaming(descriptor.topicName());

            int replication = singleBrokerMode ? 1 : descriptor.replicationFactor();
            int minIsr = singleBrokerMode ? 1 : descriptor.minInSyncReplicas();

            Map<String, String> configs = new LinkedHashMap<>();
            configs.put("min.insync.replicas", String.valueOf(minIsr));
            configs.put("retention.ms", String.valueOf(descriptor.retentionMs()));
            configs.put("cleanup.policy", descriptor.cleanupPolicy());

            plans.add(new TopicProvisioningPlan(
                    descriptor.topicName(),
                    descriptor.partitionCount(),
                    replication,
                    Collections.unmodifiableMap(configs)
            ));
        }

        log.info("Built {} topic provisioning plans (singleBrokerMode={})", plans.size(), singleBrokerMode);
        return Collections.unmodifiableList(plans);
    }

    /**
     * Validates that the topic registry satisfies all governance invariants:
     * - Every topic name adheres to the naming convention.
     * - Every descriptor has an owning domain and producing service.
     * - Every primary domain topic defines a non-empty partition key.
     * - Paired .retry and .dlq topics exist for every primary domain topic.
     */
    public boolean validateRegistryIntegrity() {
        for (KafkaTopicDescriptor descriptor : topicRegistry.getAllDescriptors()) {
            topicRegistry.validateTopicNaming(descriptor.topicName());

            if (descriptor.owningDomain() == null || descriptor.owningDomain().isBlank()) {
                throw new IllegalStateException("Topic " + descriptor.topicName() + " missing owning domain");
            }
            if (descriptor.producingService() == null || descriptor.producingService().isBlank()) {
                throw new IllegalStateException("Topic " + descriptor.topicName() + " missing producing service");
            }

            // Primary domain topics (not .retry or .dlq) must define partition key and paired failure topics
            if (!descriptor.topicName().endsWith(".retry") && !descriptor.topicName().endsWith(".dlq")) {
                if (descriptor.partitionKey() == null || descriptor.partitionKey().isBlank()) {
                    throw new IllegalStateException("Topic " + descriptor.topicName() + " missing partition key");
                }
                if (!topicRegistry.isRegistered(descriptor.retryTopicName())) {
                    throw new IllegalStateException("Missing paired retry topic for " + descriptor.topicName());
                }
                if (!topicRegistry.isRegistered(descriptor.deadLetterTopicName())) {
                    throw new IllegalStateException("Missing paired DLQ topic for " + descriptor.topicName());
                }
            }
        }
        return true;
    }
}
