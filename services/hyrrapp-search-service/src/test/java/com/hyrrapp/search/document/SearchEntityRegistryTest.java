package com.hyrrapp.search.document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 06: Search Entity Registry Validation Test")
class SearchEntityRegistryTest {

    private final SearchEntityRegistry registry = new SearchEntityRegistry();

    @Test
    @DisplayName("Pre-Registration: Verifies canonical entities (JOB, CANDIDATE, COMPANY) are registered")
    void testPreRegisteredEntities() {
        assertThat(registry.size()).isGreaterThanOrEqualTo(3);
        assertThat(registry.isRegistered(SearchEntityType.JOB)).isTrue();
        assertThat(registry.isRegistered(SearchEntityType.CANDIDATE)).isTrue();
        assertThat(registry.isRegistered(SearchEntityType.COMPANY)).isTrue();
    }

    @Test
    @DisplayName("Metadata Integrity: Job entity has correct authoritative service and capability sets")
    void testJobMetadataIntegrity() {
        SearchEntityMetadata jobMeta = registry.get(SearchEntityType.JOB);

        assertThat(jobMeta.getLabel()).isEqualTo("Job Requisitions");
        assertThat(jobMeta.getAuthoritativeService()).isEqualTo("hyrrapp-jobs-service");
        assertThat(jobMeta.getSchemaVersion()).isEqualTo(1);
        assertThat(jobMeta.isTenantScoped()).isTrue();
        assertThat(jobMeta.isActive()).isTrue();
        assertThat(jobMeta.getSearchableFields()).contains("title", "description", "skills");
        assertThat(jobMeta.getFilterableFields()).contains("workMode", "employmentType", "status");
        assertThat(jobMeta.getSortableFields()).contains("createdAt", "salaryMax");
    }

    @Test
    @DisplayName("Lookup by Code: Case-insensitive string lookup returns registered metadata")
    void testLookupByCodeString() {
        SearchEntityMetadata candidateMeta = registry.getByCode("candidate");
        assertThat(candidateMeta.getEntityType()).isEqualTo(SearchEntityType.CANDIDATE);
        assertThat(candidateMeta.getAuthoritativeService()).isEqualTo("hyrrapp-profile-service");

        SearchEntityMetadata upperCompanyMeta = registry.getByCode("COMPANY");
        assertThat(upperCompanyMeta.getEntityType()).isEqualTo(SearchEntityType.COMPANY);
    }

    @Test
    @DisplayName("Validation: Registry throws IllegalArgumentException on unregistered type")
    void testRejectUnregisteredEntity() {
        assertThatThrownBy(() -> registry.getByCode("unknown_domain"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

