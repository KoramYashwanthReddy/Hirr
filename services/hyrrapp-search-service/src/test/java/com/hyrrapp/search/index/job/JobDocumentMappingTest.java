package com.hyrrapp.search.index.job;

import com.hyrrapp.search.document.JobSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.model.JobSearchProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 08: Job Document Mapping and Normalization Test")
class JobDocumentMappingTest {

    private JobSearchDocumentMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new JobSearchDocumentMapper();
    }

    @Test
    @DisplayName("Complete Mapping: Active job maps to canonical envelope with structured attributes")
    void testCompleteMapping() {
        LocalDateTime now = LocalDateTime.now();
        JobSearchProjection projection = JobSearchProjection.builder()
                .id(1001L)
                .title("Lead Cloud Security Architect")
                .companyName("FinTech Innovations")
                .companyId(88L)
                .location("Hyderabad, India")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .department("Information Security")
                .skills("AWS, Zero Trust, OpenSearch; Kubernetes, AWS")
                .salaryMin(4000000)
                .salaryMax(5500000)
                .currency("INR")
                .description("Lead the zero-trust cloud architecture across enterprise services.")
                .status("ACTIVE")
                .postedAt(now)
                .updatedAt(now)
                .easyApply(true)
                .applicantCount(18)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getId()).isEqualTo("job:1001");
        assertThat(doc.getEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(doc.getSourceId()).isEqualTo(1001L);
        assertThat(doc.getCompanyId()).isEqualTo(88L);
        assertThat(doc.getSchemaVersion()).isEqualTo(1);
        assertThat(doc.getTitle()).isEqualTo("Lead Cloud Security Architect");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(doc.getContent()).contains("Lead Cloud Security Architect", "FinTech Innovations", "Zero Trust", "Kubernetes");
        assertThat(doc.getSourceUpdatedAt()).isEqualTo(now);

        // Verify normalized skills (split by comma/semicolon, trimmed, deduplicated)
        @SuppressWarnings("unchecked")
        List<String> skills = (List<String>) doc.getAttributes().get("skills");
        assertThat(skills).containsExactly("AWS", "Zero Trust", "OpenSearch", "Kubernetes");
        assertThat(doc.getAttributes().get("skillsText")).isEqualTo("AWS Zero Trust OpenSearch Kubernetes");

        assertThat(doc.getAttributes())
                .containsEntry("companyName", "FinTech Innovations")
                .containsEntry("workMode", "HYBRID")
                .containsEntry("employmentType", "FULL_TIME")
                .containsEntry("experienceLevel", "LEAD")
                .containsEntry("department", "Information Security")
                .containsEntry("location", "Hyderabad, India")
                .containsEntry("salaryMin", 4000000)
                .containsEntry("salaryMax", 5500000)
                .containsEntry("currency", "INR")
                .containsEntry("easyApply", true)
                .containsEntry("status", "ACTIVE")
                .containsEntry("applicantCount", 18);
    }

    @Test
    @DisplayName("Lifecycle: Draft job maps to COMPANY_INTERNAL visibility")
    void testLifecycle_draftJob_mapsToCompanyInternal() {
        JobSearchProjection projection = JobSearchProjection.builder()
                .id(1002L)
                .title("Unpublished Role")
                .companyName("FinTech Innovations")
                .companyId(88L)
                .status("DRAFT")
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
    }

    @Test
    @DisplayName("Lifecycle: Paused and Closed jobs map to COMPANY_INTERNAL visibility")
    void testLifecycle_pausedAndClosed_mapsToCompanyInternal() {
        JobSearchProjection pausedJob = JobSearchProjection.builder()
                .id(1003L)
                .title("Paused Requisition")
                .companyName("FinTech Innovations")
                .companyId(88L)
                .status("PAUSED")
                .build();

        JobSearchProjection closedJob = JobSearchProjection.builder()
                .id(1004L)
                .title("Closed Position")
                .companyName("FinTech Innovations")
                .companyId(88L)
                .status("CLOSED")
                .build();

        assertThat(mapper.toDocument(pausedJob).getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
        assertThat(mapper.toDocument(closedJob).getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
    }

    @Test
    @DisplayName("Lifecycle: Deleted and Archived jobs map to DELETED visibility")
    void testLifecycle_deletedAndArchived_mapsToDeleted() {
        JobSearchProjection deletedJob = JobSearchProjection.builder()
                .id(1005L)
                .title("Purged Job")
                .companyName("FinTech Innovations")
                .companyId(88L)
                .status("DELETED")
                .build();

        JobSearchProjection archivedJob = JobSearchProjection.builder()
                .id(1006L)
                .title("Archived Job")
                .companyName("FinTech Innovations")
                .companyId(88L)
                .status("ARCHIVED")
                .build();

        assertThat(mapper.toDocument(deletedJob).getVisibility()).isEqualTo(SearchVisibility.DELETED);
        assertThat(mapper.toDocument(archivedJob).getVisibility()).isEqualTo(SearchVisibility.DELETED);
    }

    @Test
    @DisplayName("Null Safety: Missing optional fields are handled gracefully without NPE")
    void testNullSafety_missingOptionalFields() {
        JobSearchProjection projection = JobSearchProjection.builder()
                .id(1007L)
                .title(null)
                .companyName(null)
                .location(null)
                .workMode(null)
                .employmentType(null)
                .experienceLevel(null)
                .department(null)
                .skills(null)
                .salaryMin(null)
                .salaryMax(null)
                .currency(null)
                .description(null)
                .status(null)
                .postedAt(null)
                .updatedAt(null)
                .easyApply(null)
                .applicantCount(null)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getTitle()).isEqualTo("Untitled Position");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PUBLIC); // status defaults to ACTIVE
        assertThat(doc.getAttributes().get("easyApply")).isEqualTo(false);
        assertThat(doc.getAttributes().get("applicantCount")).isEqualTo(0);
        assertThat(doc.getAttributes().get("currency")).isEqualTo("INR");
        assertThat(doc.getAttributes().get("skills")).isEqualTo(List.of());
        assertThat(doc.getAttributes().get("skillsText")).isEqualTo("");
    }

    @Test
    @DisplayName("Privacy Invariant: Prohibited internal fields are never emitted into envelope")
    void testPrivacy_prohibitedAttributesExcluded() {
        JobSearchProjection projection = JobSearchProjection.builder()
                .id(1008L)
                .title("Secure Engineer")
                .companyName("SecureCorp")
                .companyId(99L)
                .status("ACTIVE")
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getAttributes())
                .doesNotContainKey("approvalNotes")
                .doesNotContainKey("approvedBy")
                .doesNotContainKey("closeReason")
                .doesNotContainKey("password")
                .doesNotContainKey("token")
                .doesNotContainKey("interviewerNotes");
    }
}

