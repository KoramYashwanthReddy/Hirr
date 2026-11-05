package com.hyrrapp.search.document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 06: Search Document Identity & Collision Avoidance Test")
class SearchDocumentIdTest {

    @Test
    @DisplayName("Deterministic Construction: Repeated calls for same entity and source ID yield identical values")
    void testDeterministicIdentity() {
        SearchDocumentId id1 = SearchDocumentId.of(SearchEntityType.JOB, 101L);
        SearchDocumentId id2 = SearchDocumentId.of(SearchEntityType.JOB, 101L);

        assertThat(id1.getValue()).isEqualTo("job:101");
        assertThat(id1).isEqualTo(id2);
        assertThat(id1.hashCode()).isEqualTo(id2.hashCode());
        assertThat(id1.toString()).isEqualTo("job:101");
    }

    @Test
    @DisplayName("Collision Prevention: Different entity types with identical source IDs produce distinct document IDs")
    void testCollisionAvoidanceAcrossEntityTypes() {
        SearchDocumentId jobId = SearchDocumentId.of(SearchEntityType.JOB, 500L);
        SearchDocumentId candidateId = SearchDocumentId.of(SearchEntityType.CANDIDATE, 500L);
        SearchDocumentId companyId = SearchDocumentId.of(SearchEntityType.COMPANY, 500L);

        assertThat(jobId.getValue()).isEqualTo("job:500");
        assertThat(candidateId.getValue()).isEqualTo("candidate:500");
        assertThat(companyId.getValue()).isEqualTo("company:500");

        assertThat(jobId).isNotEqualTo(candidateId);
        assertThat(jobId).isNotEqualTo(companyId);
        assertThat(candidateId).isNotEqualTo(companyId);
    }

    @Test
    @DisplayName("Parse Valid ID: Correctly parses valid canonical document ID string")
    void testParseValidDocumentId() {
        SearchDocumentId parsed = SearchDocumentId.parse("candidate:2048");

        assertThat(parsed.getEntityType()).isEqualTo(SearchEntityType.CANDIDATE);
        assertThat(parsed.getSourceId()).isEqualTo(2048L);
        assertThat(parsed.getValue()).isEqualTo("candidate:2048");
    }

    @Test
    @DisplayName("Validation: Rejects non-positive source IDs (0 or negative)")
    void testRejectNonPositiveSourceId() {
        assertThatThrownBy(() -> SearchDocumentId.of(SearchEntityType.JOB, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sourceId must be a positive integer");

        assertThatThrownBy(() -> SearchDocumentId.of(SearchEntityType.JOB, -5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sourceId must be a positive integer");
    }

    @Test
    @DisplayName("Validation: Rejects malformed or null id strings")
    void testRejectMalformedIdString() {
        assertThatThrownBy(() -> SearchDocumentId.parse(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> SearchDocumentId.parse("   "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> SearchDocumentId.parse("job_without_colon"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed search document id");

        assertThatThrownBy(() -> SearchDocumentId.parse("job:not_a_number"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid numeric sourceId");
    }
}

