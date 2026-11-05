package com.hyrrapp.jobs.kafka;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JobSearchKafkaProducerConfigTest {

    @Test
    @DisplayName("Kafka Producer configuration enforces zero-data-loss durability and idempotence")
    void testProducerConfigurationSettings() {
        JobSearchKafkaProducerProperties properties = new JobSearchKafkaProducerProperties();
        properties.setBootstrapServers("localhost:9094");
        properties.setAcks("all");
        properties.setEnableIdempotence(true);
        properties.setRetries(Integer.MAX_VALUE);
        properties.setDeliveryTimeoutMs(120000);
        properties.setRequestTimeoutMs(30000);
        properties.setMaxInFlightRequests(5);
        properties.setCompressionType("snappy");

        JobSearchKafkaProducerConfig config = new JobSearchKafkaProducerConfig(properties);
        Map<String, Object> props = config.buildProducerProperties();

        assertThat(props.get(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG)).isEqualTo("localhost:9094");
        assertThat(props.get(ProducerConfig.ACKS_CONFIG)).isEqualTo("all");
        assertThat(props.get(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG)).isEqualTo(true);
        assertThat(props.get(ProducerConfig.RETRIES_CONFIG)).isEqualTo(Integer.MAX_VALUE);
        assertThat(props.get(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG)).isEqualTo(120000);
        assertThat(props.get(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG)).isEqualTo(30000);
        assertThat(props.get(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION)).isEqualTo(5);
        assertThat(props.get(ProducerConfig.COMPRESSION_TYPE_CONFIG)).isEqualTo("snappy");
        assertThat(props.get(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG)).isEqualTo(StringSerializer.class);
        assertThat(props.get(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG)).isEqualTo(StringSerializer.class);
    }

    @Test
    @DisplayName("Topic configuration provisions non-destructive topics matching topic catalog")
    void testTopicConfiguration() {
        JobSearchKafkaProducerProperties properties = new JobSearchKafkaProducerProperties();
        properties.setDefaultPartitions(3);
        properties.setDefaultReplicationFactor((short) 1);

        JobSearchKafkaTopicConfig topicConfig = new JobSearchKafkaTopicConfig(properties);

        NewTopic jobsTopic = topicConfig.jobSearchEventsTopic();
        assertThat(jobsTopic.name()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(jobsTopic.numPartitions()).isEqualTo(3);
        assertThat(jobsTopic.replicationFactor()).isEqualTo((short) 1);

        NewTopic dltTopic = topicConfig.jobSearchEventsDltTopic();
        assertThat(dltTopic.name()).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT);
        assertThat(dltTopic.numPartitions()).isEqualTo(3);
        assertThat(dltTopic.replicationFactor()).isEqualTo((short) 1);
    }
}

