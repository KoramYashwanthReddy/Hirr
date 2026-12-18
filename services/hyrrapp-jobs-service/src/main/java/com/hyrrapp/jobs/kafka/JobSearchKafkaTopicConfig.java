package com.hyrrapp.jobs.kafka;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.HashMap;
import java.util.Map;

/**
 * Topic provisioning and governance configuration for HUSP Job search events.
 * <p>
 * Non-destructive: Provisioning only creates missing topics; it never alters or
 * deletes existing topics or partitions.
 */
@Configuration
public class JobSearchKafkaTopicConfig {

    private final JobSearchKafkaProducerProperties properties;

    public JobSearchKafkaTopicConfig(JobSearchKafkaProducerProperties properties) {
        this.properties = properties;
    }

    @Bean
    public KafkaAdmin jobSearchKafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        properties.applySecurityConfig(configs);
        KafkaAdmin admin = new KafkaAdmin(configs);
        // Non-destructive and resilient: do not fail application startup if Kafka broker is unavailable
        admin.setFatalIfBrokerNotAvailable(false);
        admin.setAutoCreate(properties.isAutoCreateTopics());
        return admin;
    }

    @Bean
    public NewTopic jobSearchEventsTopic() {
        return TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_JOBS)
                .partitions(properties.getDefaultPartitions())
                .replicas(properties.getDefaultReplicationFactor())
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.RETENTION_MS_CONFIG, "604800000") // 7 days retention
                .build();
    }

    @Bean
    public NewTopic jobSearchEventsDltTopic() {
        return TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT)
                .partitions(properties.getDefaultPartitions())
                .replicas(properties.getDefaultReplicationFactor())
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_DELETE)
                .config(TopicConfig.RETENTION_MS_CONFIG, "1209600000") // 14 days retention for dead-letter analysis
                .build();
    }
}

