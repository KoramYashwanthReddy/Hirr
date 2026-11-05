package com.hyrrapp.search.index.document;

import com.hyrrapp.search.document.RecruitmentDocumentSearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 10: Recruitment Document Mapping and Normalization Test")
class RecruitmentDocumentMappingTest {

    private RecruitmentDocumentSearchDocumentMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new RecruitmentDocumentSearchDocumentMapper();
    }

    @Test
    @DisplayName("Complete Mapping: Verified public document maps to canonical envelope with structured attributes")
    void testCompleteMapping() {
        LocalDateTime now = LocalDateTime.now();
        RecruitmentDocumentSearchProjection projection = RecruitmentDocumentSearchProjection.builder()
                .id(8001L)
                .title("Staff Systems Architect Hiring Rubric")
                .documentCategory("APPLICATION_ATTACHMENT")
                .companyId(99L)
                .candidateId(3050L)
                .applicationId(450L)
                .ownerId(12L)
                .originalFilename("Architect_Rubric_2026.pdf")
                .mimeType("application/pdf")
                .fileSize(1048576L)
                .fileChecksum("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .verificationStatus("VERIFIED")
                .isActive(true)
                .isPublic(true)
                .contentSummary("Official hiring evaluation rubric and technical competencies for Staff Architect positions.")
                .updatedAt(now)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getId()).isEqualTo("document:8001");
        assertThat(doc.getEntityType()).isEqualTo(SearchEntityType.DOCUMENT);
        assertThat(doc.getSourceId()).isEqualTo(8001L);
        assertThat(doc.getCompanyId()).isEqualTo(99L);
        assertThat(doc.getSchemaVersion()).isEqualTo(1);
        assertThat(doc.getTitle()).isEqualTo("Staff Systems Architect Hiring Rubric");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(doc.getContent()).contains("Staff Systems Architect Hiring Rubric", "APPLICATION_ATTACHMENT", "Architect_Rubric_2026.pdf", "Official hiring evaluation rubric");
        assertThat(doc.getSourceUpdatedAt()).isEqualTo(now);

        assertThat(doc.getAttributes())
                .containsEntry("documentCategory", "APPLICATION_ATTACHMENT")
                .containsEntry("originalFilename", "Architect_Rubric_2026.pdf")
                .containsEntry("mimeType", "application/pdf")
                .containsEntry("fileSize", 1048576L)
                .containsEntry("fileChecksum", "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .containsEntry("verificationStatus", "VERIFIED")
                .containsEntry("candidateId", 3050L)
                .containsEntry("applicationId", 450L)
                .containsEntry("ownerId", 12L)
                .containsEntry("isActive", true)
                .containsEntry("isPublic", true);
    }

    @Test
    @DisplayName("Visibility: Unverified public document maps to COMPANY_INTERNAL visibility")
    void testVisibility_unverifiedPublic_mapsToCompanyInternal() {
        RecruitmentDocumentSearchProjection projection = RecruitmentDocumentSearchProjection.builder()
                .id(8002L)
                .title("Unverified Policy Draft")
                .documentCategory("OTHER")
                .companyId(99L)
                .verificationStatus("UNVERIFIED")
                .isActive(true)
                .isPublic(true) // public flag set, but unverified
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
    }

    @Test
    @DisplayName("Visibility: Private candidate application document maps to COMPANY_INTERNAL visibility")
    void testVisibility_candidateApplicationDoc_mapsToCompanyInternal() {
        RecruitmentDocumentSearchProjection projection = RecruitmentDocumentSearchProjection.builder()
                .id(8003L)
                .title("Candidate Resume")
                .documentCategory("RESUME")
                .companyId(99L)
                .candidateId(3050L)
                .applicationId(450L)
                .verificationStatus("VERIFIED")
                .isActive(true)
                .isPublic(false) // Private document
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
    }

    @Test
    @DisplayName("Visibility: Inactive or soft-deleted document maps to DELETED visibility")
    void testVisibility_inactive_mapsToDeleted() {
        RecruitmentDocumentSearchProjection projection = RecruitmentDocumentSearchProjection.builder()
                .id(8004L)
                .title("Old Assessment Evidence")
                .documentCategory("ASSESSMENT_EVIDENCE")
                .companyId(99L)
                .verificationStatus("VERIFIED")
                .isActive(false) // Inactive/deleted
                .isPublic(true)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.DELETED);
    }

    @Test
    @DisplayName("Null Safety: Null attributes default safely without exceptions")
    void testNullAttributeSafety() {
        RecruitmentDocumentSearchProjection minimal = RecruitmentDocumentSearchProjection.builder()
                .id(8005L)
                .title(null)
                .originalFilename("Candidate_Upload.docx")
                .documentCategory(null)
                .companyId(null)
                .candidateId(null)
                .applicationId(null)
                .ownerId(null)
                .mimeType(null)
                .fileSize(null)
                .fileChecksum(null)
                .verificationStatus(null)
                .isActive(null)
                .isPublic(null)
                .contentSummary(null)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(minimal);

        assertThat(doc.getTitle()).isEqualTo("Candidate_Upload.docx");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
        assertThat(doc.getAttributes())
                .containsEntry("documentCategory", "OTHER")
                .containsEntry("originalFilename", "Candidate_Upload.docx")
                .containsEntry("mimeType", "application/octet-stream")
                .containsEntry("fileSize", 0L)
                .containsEntry("fileChecksum", "")
                .containsEntry("verificationStatus", "UNVERIFIED")
                .containsEntry("isActive", true)
                .containsEntry("isPublic", false);
    }

    @Test
    @DisplayName("Data Minimization: Sensitive storage paths and recruiter verification notes are absent")
    void testDataMinimization_excludesSensitiveFields() {
        RecruitmentDocumentSearchProjection projection = RecruitmentDocumentSearchProjection.builder()
                .id(8006L)
                .title("Offer Letter Draft")
                .documentCategory("OFFER_DOCUMENT")
                .companyId(99L)
                .candidateId(3050L)
                .verificationStatus("VERIFIED")
                .isActive(true)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getAttributes().keySet()).doesNotContain(
                "storageReference", "storageCredentials", "verificationNotes", "privateNotes",
                "password", "secret", "token", "taxId", "bankAccount", "salaryOffer"
        );
    }

    @Test
    @DisplayName("Validation: Null projection or null id throws NullPointerException")
    void testNullValidation() {
        assertThatThrownBy(() -> mapper.toDocument(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("RecruitmentDocumentSearchProjection must not be null");

        RecruitmentDocumentSearchProjection noId = RecruitmentDocumentSearchProjection.builder().title("No ID").build();
        assertThatThrownBy(() -> mapper.toDocument(noId))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Document id must not be null");
    }
}

