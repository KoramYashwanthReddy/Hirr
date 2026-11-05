package com.hyrrapp.common.search.kafka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HuspKafkaKeyBuilderTest {

    @Test
    @DisplayName("Builds deterministic partition key and extracts components")
    void testBuildAndExtractPartitionKey() {
        String tenantId = "tenant-enterprise-42";
        String aggregateId = "job-99182";

        String key = HuspKafkaKeyBuilder.buildPartitionKey(tenantId, aggregateId);
        assertThat(key).isEqualTo("tenant-enterprise-42:job-99182");

        assertThat(HuspKafkaKeyBuilder.extractTenantId(key)).isEqualTo(tenantId);
        assertThat(HuspKafkaKeyBuilder.extractAggregateId(key)).isEqualTo(aggregateId);
    }

    @Test
    @DisplayName("Rejects null or blank arguments")
    void testValidation() {
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.buildPartitionKey(null, "123"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.buildPartitionKey("", "123"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.buildPartitionKey("tenant-1", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.buildPartitionKey("tenant-1", "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Rejects malformed partition keys during extraction")
    void testExtractMalformedKey() {
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.extractTenantId("invalidkeywithoutdelimiter"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.extractAggregateId("invalidkeywithoutdelimiter"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HuspKafkaKeyBuilder.extractAggregateId(":emptytenant"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

