package com.hyrrapp.jobs.kafka;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Kafka Producer configuration for HUSP search event publishing.
 * <p>
 * Enforces:
 * <ul>
 *   <li>{@code acks=all} for zero-data-loss durability</li>
 *   <li>{@code enable.idempotence=true} to eliminate duplicate producer batches</li>
 *   <li>Deterministic {@link StringSerializer} for keys and JSON string payloads</li>
 *   <li>Safe timeouts and batch linger for efficient transport</li>
 * </ul>
 */
@Configuration
public class JobSearchKafkaProducerConfig {

    private final JobSearchKafkaProducerProperties properties;

    public JobSearchKafkaProducerConfig(JobSearchKafkaProducerProperties properties) {
        this.properties = properties;
    }

    public Map<String, Object> buildProducerProperties() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        props.put(ProducerConfig.ACKS_CONFIG, properties.getAcks());
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, properties.isEnableIdempotence());
        props.put(ProducerConfig.RETRIES_CONFIG, properties.getRetries());
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, properties.getDeliveryTimeoutMs());
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, properties.getRequestTimeoutMs());
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, properties.getMaxInFlightRequests());
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, properties.getCompressionType());
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, properties.getBatchSize());
        props.put(ProducerConfig.LINGER_MS_CONFIG, properties.getLingerMs());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        properties.applySecurityConfig(props);
        return props;
    }

    @Bean
    @ConditionalOnMissingBean(ProducerFactory.class)
    public ProducerFactory<String, String> jobSearchProducerFactory() {
        return new DefaultKafkaProducerFactory<>(buildProducerProperties());
    }

    @Bean
    @ConditionalOnMissingBean(KafkaTemplate.class)
    public KafkaTemplate<String, String> jobSearchKafkaTemplate(ProducerFactory<String, String> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }
}

