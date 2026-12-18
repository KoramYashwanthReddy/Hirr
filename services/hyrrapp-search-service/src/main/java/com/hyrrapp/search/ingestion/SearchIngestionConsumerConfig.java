package com.hyrrapp.search.ingestion;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Kafka Consumer configuration for HUSP search ingestion workers.
 * <p>
 * Enforces:
 * <ul>
 *   <li>{@code AckMode.MANUAL_IMMEDIATE} ensuring offsets commit ONLY after verified processing</li>
 *   <li>Bounded retry with exponential/fixed backoff for transient outages</li>
 *   <li>Deterministic {@link StringDeserializer} for keys and JSON string payloads</li>
 *   <li>Graceful container shutdown without abandoning in-flight records</li>
 * </ul>
 */
@Configuration
@EnableKafka
@ConditionalOnProperty(prefix = "hyrrapp.search.ingestion", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SearchIngestionConsumerConfig {

    private final SearchIngestionConsumerProperties properties;

    public SearchIngestionConsumerConfig(SearchIngestionConsumerProperties properties) {
        this.properties = properties;
    }

    public Map<String, Object> consumerConfigs() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, properties.getGroupId());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, properties.getAutoOffsetReset());
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false); // Manual immediate commit required!
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, properties.getMaxPollRecords());
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, properties.getMaxPollIntervalMs());
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, properties.getSessionTimeoutMs());
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, properties.getHeartbeatIntervalMs());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        applySecurityConfig(props);
        return props;
    }

    @Bean
    public ConsumerFactory<String, String> searchIngestionConsumerFactory() {
        return new DefaultKafkaConsumerFactory<>(consumerConfigs());
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> searchIngestionKafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory) {

        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setConcurrency(properties.getConcurrency());
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setShutdownTimeout(properties.getShutdownTimeoutMs());

        // Bounded retries for transient exceptions
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                new FixedBackOff(properties.getBackoffIntervalMs(), properties.getMaxRetryAttempts())
        );
        factory.setCommonErrorHandler(errorHandler);

        return factory;
    }

    @Bean
    public ProducerFactory<String, String> searchDltProducerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        applySecurityConfig(props);
        return new DefaultKafkaProducerFactory<>(props);
    }

    private void applySecurityConfig(Map<String, Object> props) {
        String protocol = properties.getSecurityProtocol();
        if (protocol != null && !protocol.isBlank() && !"PLAINTEXT".equalsIgnoreCase(protocol.trim())) {
            String normalizedProtocol = protocol.trim();
            props.put("security.protocol", normalizedProtocol);
            if (normalizedProtocol.contains("SASL")) {
                if (properties.getSaslMechanism() != null && !properties.getSaslMechanism().isBlank()) {
                    props.put("sasl.mechanism", properties.getSaslMechanism().trim());
                }
                if (properties.getSaslJaasConfig() != null && !properties.getSaslJaasConfig().isBlank()) {
                    props.put("sasl.jaas.config", properties.getSaslJaasConfig());
                }
            }
            if (normalizedProtocol.contains("SSL")) {
                if (properties.getSslTruststoreLocation() != null && !properties.getSslTruststoreLocation().isBlank()) {
                    props.put("ssl.truststore.location", properties.getSslTruststoreLocation().trim());
                }
                if (properties.getSslTruststorePassword() != null) {
                    props.put("ssl.truststore.password", properties.getSslTruststorePassword());
                }
                if (properties.getSslEndpointIdentificationAlgorithm() != null) {
                    props.put("ssl.endpoint.identification.algorithm",
                            properties.getSslEndpointIdentificationAlgorithm().trim());
                }
                if (properties.getSslKeystoreLocation() != null && !properties.getSslKeystoreLocation().isBlank()) {
                    props.put("ssl.keystore.location", properties.getSslKeystoreLocation().trim());
                    if (properties.getSslKeystorePassword() != null) {
                        props.put("ssl.keystore.password", properties.getSslKeystorePassword());
                    }
                    if (properties.getSslKeyPassword() != null) {
                        props.put("ssl.key.password", properties.getSslKeyPassword());
                    }
                }
            }
        }
    }

    @Bean
    public KafkaTemplate<String, String> searchDltKafkaTemplate(ProducerFactory<String, String> searchDltProducerFactory) {
        return new KafkaTemplate<>(searchDltProducerFactory);
    }

    @Bean
    public KafkaAdmin searchIngestionKafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        applySecurityConfig(configs);
        KafkaAdmin admin = new KafkaAdmin(configs);
        admin.setFatalIfBrokerNotAvailable(false);
        return admin;
    }

    @Bean
    public KafkaAdmin.NewTopics searchIngestionTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_JOBS).partitions(3).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_JOBS + ".dlt").partitions(1).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_CANDIDATES).partitions(3).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_CANDIDATES + ".dlt").partitions(1).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_COMPANIES).partitions(3).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_COMPANIES + ".dlt").partitions(1).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_CONTENT).partitions(3).replicas(1).build(),
                TopicBuilder.name(HuspKafkaTopicCatalog.TOPIC_CONTENT + ".dlt").partitions(1).replicas(1).build()
        );
    }
}
