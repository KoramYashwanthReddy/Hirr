package com.hyrrapp.search.index.multitenant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 11: Index Family Definitions and Governance Test")
class IndexFamilyTest {

    @Test
    @DisplayName("Constants: All 4 managed families adhere to HUSP naming and alias standards")
    void testIndexFamilyConstants() {
        IndexFamily candidate = IndexFamily.CANDIDATE;
        assertThat(candidate.getCode()).isEqualTo("candidate");
        assertThat(candidate.getPhysicalIndexName()).isEqualTo("hirrapp_candidates_v1");
        assertThat(candidate.getReadAlias()).isEqualTo("hirrapp_candidates_read");
        assertThat(candidate.getWriteAlias()).isEqualTo("hirrapp_candidates_write");
        assertThat(candidate.getSchemaVersion()).isEqualTo(1);
        assertThat(candidate.isTenantScoped()).isFalse();

        IndexFamily job = IndexFamily.JOB;
        assertThat(job.getCode()).isEqualTo("job");
        assertThat(job.getPhysicalIndexName()).isEqualTo("hirrapp_jobs_v1");
        assertThat(job.getReadAlias()).isEqualTo("hirrapp_jobs_read");
        assertThat(job.getWriteAlias()).isEqualTo("hirrapp_jobs_write");
        assertThat(job.isTenantScoped()).isTrue();

        IndexFamily company = IndexFamily.COMPANY;
        assertThat(company.getCode()).isEqualTo("company");
        assertThat(company.getPhysicalIndexName()).isEqualTo("hirrapp_companies_v1");
        assertThat(company.getReadAlias()).isEqualTo("hirrapp_companies_read");
        assertThat(company.getWriteAlias()).isEqualTo("hirrapp_companies_write");
        assertThat(company.isTenantScoped()).isFalse();

        IndexFamily document = IndexFamily.DOCUMENT;
        assertThat(document.getCode()).isEqualTo("document");
        assertThat(document.getPhysicalIndexName()).isEqualTo("hirrapp_documents_v1");
        assertThat(document.getReadAlias()).isEqualTo("hirrapp_documents_read");
        assertThat(document.getWriteAlias()).isEqualTo("hirrapp_documents_write");
        assertThat(document.isTenantScoped()).isTrue();
    }

    @Test
    @DisplayName("Lookup by Code: Case-insensitive code resolution returns matching family")
    void testLookupByCode() {
        assertThat(IndexFamily.fromCode("job")).isEqualTo(IndexFamily.JOB);
        assertThat(IndexFamily.fromCode("CANDIDATE")).isEqualTo(IndexFamily.CANDIDATE);
        assertThat(IndexFamily.fromCode("company")).isEqualTo(IndexFamily.COMPANY);
        assertThat(IndexFamily.fromCode("DOCUMENT")).isEqualTo(IndexFamily.DOCUMENT);

        assertThatThrownBy(() -> IndexFamily.fromCode("unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown index family code");
    }

    @Test
    @DisplayName("Lookup by Physical Name: Case-insensitive resolution matches physical index")
    void testLookupByPhysicalIndex() {
        assertThat(IndexFamily.fromPhysicalIndex("hirrapp_jobs_v1")).isEqualTo(IndexFamily.JOB);
        assertThat(IndexFamily.fromPhysicalIndex("HIRRAPP_CANDIDATES_V1")).isEqualTo(IndexFamily.CANDIDATE);

        assertThatThrownBy(() -> IndexFamily.fromPhysicalIndex("invalid_index"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown physical index name");
    }

    @Test
    @DisplayName("Lookup by Alias: Case-insensitive resolution matches read and write aliases")
    void testLookupByAlias() {
        assertThat(IndexFamily.fromAlias("hirrapp_jobs_read")).isEqualTo(IndexFamily.JOB);
        assertThat(IndexFamily.fromAlias("hirrapp_jobs_write")).isEqualTo(IndexFamily.JOB);
        assertThat(IndexFamily.fromAlias("HIRRAPP_DOCUMENTS_READ")).isEqualTo(IndexFamily.DOCUMENT);

        assertThatThrownBy(() -> IndexFamily.fromAlias("unknown_alias"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown index alias");
    }

    @Test
    @DisplayName("Target Matching: matchesTarget accurately verifies physical or alias targets")
    void testMatchesTarget() {
        IndexFamily job = IndexFamily.JOB;
        assertThat(job.matchesTarget("hirrapp_jobs_v1")).isTrue();
        assertThat(job.matchesTarget("hirrapp_jobs_read")).isTrue();
        assertThat(job.matchesTarget("hirrapp_jobs_write")).isTrue();
        assertThat(job.matchesTarget("hirrapp_candidates_v1")).isFalse();
        assertThat(job.matchesTarget("")).isFalse();
        assertThat(job.matchesTarget(null)).isFalse();
    }
}

