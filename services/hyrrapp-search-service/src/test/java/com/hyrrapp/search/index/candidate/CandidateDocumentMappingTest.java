package com.hyrrapp.search.index.candidate;

import com.hyrrapp.search.document.CandidateSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.model.CandidateSearchProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 07: Candidate Document Mapping and Normalization Test")
class CandidateDocumentMappingTest {

    private CandidateSearchDocumentMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CandidateSearchDocumentMapper();
    }

    @Test
    @DisplayName("Complete Mapping: Authoritative projection maps to canonical envelope with structured attributes")
    void testCompleteMapping() {
        LocalDateTime now = LocalDateTime.now();
        CandidateSearchProjection projection = CandidateSearchProjection.builder()
                .id(777L)
                .userId(101L)
                .fullName("Sarah Connor")
                .headline("Principal Distributed Systems Engineer")
                .location("Seattle, WA, USA")
                .skills("Java, Kafka, OpenSearch; Distributed Systems, Java")
                .experienceYears(12)
                .currentCompany("Cyberdyne Systems")
                .avatarUrl("https://assets.hirrapp.com/avatars/777.png")
                .publicProfile(true)
                .searchable(true)
                .updatedAt(now)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getId()).isEqualTo("candidate:777");
        assertThat(doc.getEntityType()).isEqualTo(SearchEntityType.CANDIDATE);
        assertThat(doc.getSourceId()).isEqualTo(777L);
        assertThat(doc.getCompanyId()).isNull(); // Global candidate
        assertThat(doc.getSchemaVersion()).isEqualTo(1);
        assertThat(doc.getTitle()).isEqualTo("Sarah Connor");
        assertThat(doc.getAttributes().get("headline")).isEqualTo("Principal Distributed Systems Engineer");
        assertThat(doc.getContent()).contains("Sarah Connor", "Principal Distributed Systems Engineer", "Cyberdyne Systems");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(doc.getSourceUpdatedAt()).isEqualTo(now);

        // Verify normalized skills array (comma & semicolon split, trimmed, deduplicated)
        @SuppressWarnings("unchecked")
        List<String> skills = (List<String>) doc.getAttributes().get("skills");
        assertThat(skills).containsExactly("Java", "Kafka", "OpenSearch", "Distributed Systems");
        assertThat(doc.getAttributes().get("skillsText")).isEqualTo("Java Kafka OpenSearch Distributed Systems");

        assertThat(doc.getAttributes())
                .containsEntry("userId", 101L)
                .containsEntry("headline", "Principal Distributed Systems Engineer")
                .containsEntry("location", "Seattle, WA, USA")
                .containsEntry("experienceYears", 12)
                .containsEntry("currentCompany", "Cyberdyne Systems")
                .containsEntry("avatarUrl", "https://assets.hirrapp.com/avatars/777.png")
                .containsEntry("publicProfile", true)
                .containsEntry("searchable", true);
    }

    @Test
    @DisplayName("Visibility: Public profile but searchable=false maps to PRIVATE visibility")
    void testVisibility_searchableFalse_mapsToPrivate() {
        CandidateSearchProjection projection = CandidateSearchProjection.builder()
                .id(888L)
                .userId(102L)
                .fullName("John Smith")
                .publicProfile(true)
                .searchable(false)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PRIVATE);
    }

    @Test
    @DisplayName("Visibility: Public profile false maps to PRIVATE visibility regardless of searchable flag")
    void testVisibility_publicProfileFalse_mapsToPrivate() {
        CandidateSearchProjection projection = CandidateSearchProjection.builder()
                .id(889L)
                .userId(103L)
                .fullName("Jane Doe")
                .publicProfile(false)
                .searchable(true)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PRIVATE);
    }

    @Test
    @DisplayName("Null Safety: Missing optional fields are handled gracefully without NPE")
    void testNullSafety_missingOptionalFields() {
        CandidateSearchProjection projection = CandidateSearchProjection.builder()
                .id(999L)
                .userId(104L)
                .fullName(null) // Missing name defaults to Anonymous Candidate
                .headline(null)
                .location(null)
                .skills(null)
                .experienceYears(null)
                .currentCompany(null)
                .avatarUrl(null)
                .publicProfile(null)
                .searchable(null)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getTitle()).isEqualTo("Anonymous Candidate");
        assertThat(doc.getAttributes().get("headline")).isEqualTo("");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PRIVATE);
        assertThat(doc.getAttributes().get("experienceYears")).isEqualTo(0);
        assertThat(doc.getAttributes().get("skills")).isEqualTo(List.of());
        assertThat(doc.getAttributes().get("skillsText")).isEqualTo("");
    }

    @Test
    @DisplayName("Privacy Invariant: Prohibited sensitive attributes are never emitted into envelope")
    void testPrivacy_prohibitedAttributesExcluded() {
        CandidateSearchProjection projection = CandidateSearchProjection.builder()
                .id(555L)
                .userId(105L)
                .fullName("Confidential Candidate")
                .publicProfile(true)
                .searchable(true)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getAttributes())
                .doesNotContainKey("password")
                .doesNotContainKey("token")
                .doesNotContainKey("phone")
                .doesNotContainKey("email")
                .doesNotContainKey("secret")
                .doesNotContainKey("ssn")
                .doesNotContainKey("dateOfBirth");
    }
}
