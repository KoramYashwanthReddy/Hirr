package com.hyrrapp.search.index.job;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 08: Job Index Definition and Schema Configuration Test")
class JobIndexDefinitionTest {

    private JobIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        indexDefinition = new JobIndexDefinition();
    }

    @Test
    @DisplayName("Canonical Constants: Index name and aliases follow HUSP naming governance")
    void testIndexConstants() {
        assertThat(indexDefinition.getIndexName()).isEqualTo("hirrapp_jobs_v1");
        assertThat(indexDefinition.getReadAlias()).isEqualTo("hirrapp_jobs_read");
        assertThat(indexDefinition.getWriteAlias()).isEqualTo("hirrapp_jobs_write");
        assertThat(indexDefinition.getSchemaVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("Mapping Resource: OpenSearch mapping JSON loads from classpath and is non-empty")
    void testMappingJsonLoads() {
        String json = indexDefinition.getMappingJson();

        assertThat(json).isNotNull().isNotBlank();
        assertThat(json).contains("job_keyword_normalizer");
        assertThat(json).contains("job_title_analyzer");
        assertThat(json).contains("job_text_analyzer");
        assertThat(json).contains("\"dynamic\": \"strict\"");
    }

    @Test
    @DisplayName("Caching: Subsequent calls return cached mapping JSON without reloading")
    void testMappingJsonCaching() {
        String first = indexDefinition.getMappingJson();
        String second = indexDefinition.getMappingJson();

        assertThat(first).isSameAs(second);
    }
}

