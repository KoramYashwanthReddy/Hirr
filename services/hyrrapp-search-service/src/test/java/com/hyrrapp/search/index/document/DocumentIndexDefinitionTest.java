package com.hyrrapp.search.index.document;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 10: Document Index Definition and Schema Configuration Test")
class DocumentIndexDefinitionTest {

    private DocumentIndexDefinition indexDefinition;

    @BeforeEach
    void setUp() {
        indexDefinition = new DocumentIndexDefinition();
    }

    @Test
    @DisplayName("Canonical Constants: Index name and aliases follow HUSP naming governance")
    void testIndexConstants() {
        assertThat(indexDefinition.getIndexName()).isEqualTo("hirrapp_documents_v1");
        assertThat(indexDefinition.getReadAlias()).isEqualTo("hirrapp_documents_read");
        assertThat(indexDefinition.getWriteAlias()).isEqualTo("hirrapp_documents_write");
        assertThat(indexDefinition.getSchemaVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("Mapping Resource: OpenSearch mapping JSON loads from classpath and is non-empty")
    void testMappingJsonLoads() {
        String json = indexDefinition.getMappingJson();

        assertThat(json).isNotNull().isNotBlank();
        assertThat(json).contains("document_keyword_normalizer");
        assertThat(json).contains("document_name_analyzer");
        assertThat(json).contains("document_text_analyzer");
        assertThat(json).contains("\"dynamic\": \"strict\"");
        assertThat(json).contains("\"documentCategory\":");
        assertThat(json).contains("\"originalFilename\":");
    }

    @Test
    @DisplayName("Caching: Subsequent calls return cached mapping JSON without reloading")
    void testMappingJsonCaching() {
        String first = indexDefinition.getMappingJson();
        String second = indexDefinition.getMappingJson();

        assertThat(first).isSameAs(second);
    }
}

