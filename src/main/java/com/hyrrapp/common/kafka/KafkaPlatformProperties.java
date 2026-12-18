package com.hyrrapp.common.kafka;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Configuration Properties for Apache Kafka Platform & Clients.
 * Binds to prefix 'hyrrapp.kafka'.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.kafka")
public class KafkaPlatformProperties {

    /** Kafka bootstrap servers string (comma-delimited) */
    private String bootstrapServers = "localhost:9092";

    /** Client identifier prefix */
    private String clientIdPrefix = "hyrrapp-client";

    /** Security protocol (PLAINTEXT, SASL_PLAINTEXT, SSL, SASL_SSL) */
    private String securityProtocol = "PLAINTEXT";

    /** SASL mechanism (e.g. SCRAM-SHA-512, PLAIN) */
    private String saslMechanism = "SCRAM-SHA-512";

    /** Externalized JAAS configuration string */
    private String saslJaasConfig;

    /** SSL truststore location */
    private String sslTruststoreLocation;

    /** SSL truststore password */
    private String sslTruststorePassword;

    /** SSL endpoint identification algorithm ('https' enforces hostname verification) */
    private String sslEndpointIdentificationAlgorithm = "https";

    /** Optional SSL keystore location for mTLS */
    private String sslKeystoreLocation;

    /** Optional SSL keystore password */
    private String sslKeystorePassword;

    /** Optional SSL key password */
    private String sslKeyPassword;

    /** Producer: Acknowledgement policy ('all', '-1', '1', '0') */
    private String producerAcks = "all";

    /** Producer: Idempotence guarantee */
    private boolean producerIdempotence = true;

    /** Producer: Maximum send attempts */
    private int producerRetries = 10;

    /** Producer: Maximum in-flight requests per broker connection */
    private int producerMaxInFlightRequests = 5;

    /** Producer: Delivery timeout in milliseconds */
    private int producerDeliveryTimeoutMs = 120_000; // 2 minutes

    /** Producer: Request timeout in milliseconds */
    private int producerRequestTimeoutMs = 30_000; // 30 seconds

    /** Producer: Linger delay in milliseconds for batching */
    private int producerLingerMs = 20;

    /** Producer: Batch size in bytes (32 KB) */
    private int producerBatchSizeBytes = 32_768;

    /** Producer: Compression codec ('snappy', 'lz4', 'zstd', 'none') */
    private String producerCompressionType = "snappy";

    /** Producer: Total buffer memory in bytes (32 MB) */
    private long producerBufferMemoryBytes = 33_554_432L;

    /** Consumer: Auto-commit disabled to guarantee at-least-once reliability */
    private boolean consumerEnableAutoCommit = false;

    /** Consumer: Offset reset policy ('earliest', 'latest', 'none') */
    private String consumerAutoOffsetReset = "earliest";

    /** Consumer: Max records per poll */
    private int consumerMaxPollRecords = 100;

    /** Consumer: Max poll interval before rebalance in milliseconds (5 mins) */
    private int consumerMaxPollIntervalMs = 300_000;

    /** Consumer: Session timeout in milliseconds */
    private int consumerSessionTimeoutMs = 45_000;

    /** Consumer: Heartbeat interval in milliseconds */
    private int consumerHeartbeatIntervalMs = 15_000;

    /** Builds standardized producer configuration map */
    public Map<String, Object> buildProducerProperties() {
        Map<String, Object> props = new HashMap<>();
        props.put("bootstrap.servers", bootstrapServers);
        props.put("acks", producerAcks);
        props.put("enable.idempotence", producerIdempotence);
        props.put("retries", producerRetries);
        props.put("max.in.flight.requests.per.connection", producerMaxInFlightRequests);
        props.put("delivery.timeout.ms", producerDeliveryTimeoutMs);
        props.put("request.timeout.ms", producerRequestTimeoutMs);
        props.put("linger.ms", producerLingerMs);
        props.put("batch.size", producerBatchSizeBytes);
        props.put("compression.type", producerCompressionType);
        props.put("buffer.memory", producerBufferMemoryBytes);
        props.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        props.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");

        applySecurityConfig(props);
        return props;
    }

    /** Builds standardized consumer configuration map */
    public Map<String, Object> buildConsumerProperties(String groupId) {
        if (groupId == null || groupId.isBlank()) {
            throw new IllegalArgumentException("groupId must not be null or blank");
        }
        Map<String, Object> props = new HashMap<>();
        props.put("bootstrap.servers", bootstrapServers);
        props.put("group.id", groupId);
        props.put("enable.auto.commit", consumerEnableAutoCommit);
        props.put("auto.offset.reset", consumerAutoOffsetReset);
        props.put("max.poll.records", consumerMaxPollRecords);
        props.put("max.poll.interval.ms", consumerMaxPollIntervalMs);
        props.put("session.timeout.ms", consumerSessionTimeoutMs);
        props.put("heartbeat.interval.ms", consumerHeartbeatIntervalMs);
        props.put("key.deserializer", "org.apache.kafka.common.serialization.StringDeserializer");
        props.put("value.deserializer", "org.apache.kafka.common.serialization.StringDeserializer");

        applySecurityConfig(props);
        return props;
    }

    private void applySecurityConfig(Map<String, Object> props) {
        if (securityProtocol != null && !"PLAINTEXT".equalsIgnoreCase(securityProtocol)) {
            props.put("security.protocol", securityProtocol);
            if (securityProtocol.contains("SASL")) {
                props.put("sasl.mechanism", saslMechanism);
                if (saslJaasConfig != null && !saslJaasConfig.isBlank()) {
                    props.put("sasl.jaas.config", saslJaasConfig);
                }
            }
            if (securityProtocol.contains("SSL")) {
                if (sslTruststoreLocation != null && !sslTruststoreLocation.isBlank()) {
                    props.put("ssl.truststore.location", sslTruststoreLocation);
                }
                if (sslTruststorePassword != null) {
                    props.put("ssl.truststore.password", sslTruststorePassword);
                }
                if (sslEndpointIdentificationAlgorithm != null) {
                    props.put("ssl.endpoint.identification.algorithm", sslEndpointIdentificationAlgorithm);
                }
                if (sslKeystoreLocation != null && !sslKeystoreLocation.isBlank()) {
                    props.put("ssl.keystore.location", sslKeystoreLocation);
                    if (sslKeystorePassword != null) {
                        props.put("ssl.keystore.password", sslKeystorePassword);
                    }
                    if (sslKeyPassword != null) {
                        props.put("ssl.key.password", sslKeyPassword);
                    }
                }
            }
        }
    }

    @Override
    public String toString() {
        // Redacts secret credentials to protect application logs
        return "KafkaPlatformProperties{" +
                "bootstrapServers='" + bootstrapServers + '\'' +
                ", securityProtocol='" + securityProtocol + '\'' +
                ", saslMechanism='" + saslMechanism + '\'' +
                ", saslJaasConfig='[REDACTED]'" +
                ", producerAcks='" + producerAcks + '\'' +
                ", producerIdempotence=" + producerIdempotence +
                ", consumerEnableAutoCommit=" + consumerEnableAutoCommit +
                '}';
    }
}
