package com.hyrrapp.common.search.kafka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HuspKafkaTopicCatalogTest {

    @Test
    @DisplayName("Topic catalog provides valid governed topic names")
    void testTopicCatalogNames() {
        assertThat(HuspKafkaTopicCatalog.TOPIC_JOBS).isEqualTo("husp.events.jobs.v1");
        assertThat(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT).isEqualTo("husp.events.jobs.v1.dlt");
        assertThat(HuspKafkaTopicCatalog.TOPIC_CANDIDATES).isEqualTo("husp.events.candidates.v1");
        assertThat(HuspKafkaTopicCatalog.TOPIC_COMPANIES).isEqualTo("husp.events.companies.v1");
        assertThat(HuspKafkaTopicCatalog.TOPIC_CONTENT).isEqualTo("husp.events.content.v1");

        assertThat(HuspKafkaTopicCatalog.getAllTopicNames()).containsExactlyInAnyOrder(
                HuspKafkaTopicCatalog.TOPIC_JOBS,
                HuspKafkaTopicCatalog.TOPIC_CANDIDATES,
                HuspKafkaTopicCatalog.TOPIC_COMPANIES,
                HuspKafkaTopicCatalog.TOPIC_CONTENT
        );
    }

    @Test
    @DisplayName("Metadata contains valid partition and DLT configuration")
    void testTopicMetadata() {
        HuspKafkaTopicCatalog.TopicMetadata jobsMeta = HuspKafkaTopicCatalog.getMetadata(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(jobsMeta).isNotNull();
        assertThat(jobsMeta.topicName()).isEqualTo("husp.events.jobs.v1");
        assertThat(jobsMeta.dltTopicName()).isEqualTo("husp.events.jobs.v1.dlt");
        assertThat(jobsMeta.aggregateType()).isEqualTo("JOB_POSTING");
        assertThat(jobsMeta.defaultPartitions()).isGreaterThan(0);
        assertThat(jobsMeta.defaultReplicationFactor()).isGreaterThanOrEqualTo((short) 1);
    }

    @Test
    @DisplayName("Topic name validator correctly validates governance conventions")
    void testTopicNameValidation() {
        assertThat(HuspKafkaTopicCatalog.isValidTopicName("husp.events.jobs.v1")).isTrue();
        assertThat(HuspKafkaTopicCatalog.isValidTopicName("husp.events.jobs.v1.dlt")).isTrue();
        assertThat(HuspKafkaTopicCatalog.isValidTopicName("husp.events.candidates.v2")).isTrue();

        // Invalid names
        assertThat(HuspKafkaTopicCatalog.isValidTopicName("jobs_topic")).isFalse();
        assertThat(HuspKafkaTopicCatalog.isValidTopicName("husp.events.jobs")).isFalse();
        assertThat(HuspKafkaTopicCatalog.isValidTopicName("")).isFalse();
        assertThat(HuspKafkaTopicCatalog.isValidTopicName(null)).isFalse();
    }

    @Test
    @DisplayName("Resolves topic for supported aggregate types")
    void testResolveTopicForAggregate() {
        assertThat(HuspKafkaTopicCatalog.resolveTopicForAggregate("JOB")).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(HuspKafkaTopicCatalog.resolveTopicForAggregate("JOB_POSTING")).isEqualTo(HuspKafkaTopicCatalog.TOPIC_JOBS);
        assertThat(HuspKafkaTopicCatalog.resolveTopicForAggregate("CANDIDATE")).isEqualTo(HuspKafkaTopicCatalog.TOPIC_CANDIDATES);
        assertThat(HuspKafkaTopicCatalog.resolveTopicForAggregate("COMPANY")).isEqualTo(HuspKafkaTopicCatalog.TOPIC_COMPANIES);
        assertThat(HuspKafkaTopicCatalog.resolveTopicForAggregate("RECRUITMENT_CONTENT")).isEqualTo(HuspKafkaTopicCatalog.TOPIC_CONTENT);

        assertThatThrownBy(() -> HuspKafkaTopicCatalog.resolveTopicForAggregate("UNKNOWN_TYPE"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HuspKafkaTopicCatalog.resolveTopicForAggregate(""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

