package com.hyrrapp.search.index.company;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 09: Company Index Definition and Schema Configuration Test")
class CompanyIndexDefinitionTest {

    private CompanyIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        indexDefinition = new CompanyIndexDefinition();
    }

    @Test
    @DisplayName("Canonical Constants: Index name and aliases follow HUSP naming governance")
    void testIndexConstants() {
        assertThat(indexDefinition.getIndexName()).isEqualTo("hirrapp_companies_v1");
        assertThat(indexDefinition.getReadAlias()).isEqualTo("hirrapp_companies_read");
        assertThat(indexDefinition.getWriteAlias()).isEqualTo("hirrapp_companies_write");
        assertThat(indexDefinition.getSchemaVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("Mapping Resource: OpenSearch mapping JSON loads from classpath and is non-empty")
    void testMappingJsonLoads() {
        String json = indexDefinition.getMappingJson();

        assertThat(json).isNotNull().isNotBlank();
        assertThat(json).contains("company_keyword_normalizer");
        assertThat(json).contains("company_name_analyzer");
        assertThat(json).contains("company_text_analyzer");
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

