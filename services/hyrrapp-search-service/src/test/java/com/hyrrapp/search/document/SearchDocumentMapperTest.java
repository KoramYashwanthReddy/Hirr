package com.hyrrapp.search.document;

import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 06: Search Document Mapper Validation Test")
class SearchDocumentMapperTest {

    private final JobSearchDocumentMapper jobMapper = new JobSearchDocumentMapper();
    private final CompanySearchDocumentMapper companyMapper = new CompanySearchDocumentMapper();
    private final CandidateSearchDocumentMapper candidateMapper = new CandidateSearchDocumentMapper();
    private final RecruitmentDocumentSearchDocumentMapper documentMapper = new RecruitmentDocumentSearchDocumentMapper();

    @Test
    @DisplayName("Job Mapping: Active job correctly maps to PUBLIC search document with structured attributes")
    void testMapJobSearchProjection() {
        JobSearchProjection job = JobSearchProjection.builder()
                .id(101L)
                .title("Senior Java 21 Engineer")
                .companyName("TechCorp")
                .companyId(42L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .skills("Java, Spring Boot, OpenSearch")
                .salaryMin(2000000)
                .salaryMax(3000000)
                .status("ACTIVE")
                .postedAt(LocalDateTime.now())
                .easyApply(true)
                .applicantCount(5)
                .build();

        SearchDocumentEnvelope envelope = jobMapper.toDocument(job);

        assertThat(envelope.getId()).isEqualTo("job:101");
        assertThat(envelope.getEntityType()).isEqualTo(SearchEntityType.JOB);
        assertThat(envelope.getSourceId()).isEqualTo(101L);
        assertThat(envelope.getCompanyId()).isEqualTo(42L);
        assertThat(envelope.getTitle()).isEqualTo("Senior Java 21 Engineer");
        assertThat(envelope.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(envelope.getContent()).contains("Senior Java 21 Engineer", "TechCorp", "Bengaluru", "OpenSearch");
        assertThat(envelope.getAttributes())
                .containsEntry("workMode", "REMOTE")
                .containsEntry("employmentType", "FULL_TIME")
                .containsEntry("salaryMin", 2000000)
                .containsEntry("easyApply", true);
    }

    @Test
    @DisplayName("Company Mapping: Verified company correctly maps to PUBLIC search document")
    void testMapCompanySearchProjection() {
        CompanySearchProjection company = CompanySearchProjection.builder()
                .id(88L)
                .name("Global Enterprise Solutions")
                .industry("Enterprise Software")
                .location("Hyderabad")
                .description("Cloud software services provider")
                .sizeRange("500-1000")
                .activeJobsCount(12)
                .verified(true)
                .status("ACTIVE")
                .build();

        SearchDocumentEnvelope envelope = companyMapper.toDocument(company);

        assertThat(envelope.getId()).isEqualTo("company:88");
        assertThat(envelope.getEntityType()).isEqualTo(SearchEntityType.COMPANY);
        assertThat(envelope.getSourceId()).isEqualTo(88L);
        assertThat(envelope.getTitle()).isEqualTo("Global Enterprise Solutions");
        assertThat(envelope.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(envelope.getAttributes())
                .containsEntry("industry", "Enterprise Software")
                .containsEntry("verified", true)
                .containsEntry("activeJobsCount", 12);
    }

    @Test
    @DisplayName("Candidate Mapping: Private profile correctly maps to PRIVATE search visibility")
    void testMapCandidateSearchProjection_privateProfile() {
        CandidateSearchProjection candidate = CandidateSearchProjection.builder()
                .id(2048L)
                .userId(1005L)
                .fullName("John Doe")
                .headline("Principal Architect")
                .location("Pune, India")
                .skills("Java, Distributed Systems")
                .experienceYears(15)
                .currentCompany("Innovate Inc")
                .publicProfile(false) // Restricted profile
                .searchable(false)
                .build();

        SearchDocumentEnvelope envelope = candidateMapper.toDocument(candidate);

        assertThat(envelope.getId()).isEqualTo("candidate:2048");
        assertThat(envelope.getEntityType()).isEqualTo(SearchEntityType.CANDIDATE);
        assertThat(envelope.getSourceId()).isEqualTo(2048L);
        assertThat(envelope.getTitle()).isEqualTo("John Doe");
        assertThat(envelope.getVisibility()).isEqualTo(SearchVisibility.PRIVATE);
        assertThat(envelope.getAttributes())
                .containsEntry("experienceYears", 15)
                .containsEntry("publicProfile", false);
    }

    @Test
    @DisplayName("Document Mapping: Recruitment document correctly maps to canonical search document with attributes")
    void testMapRecruitmentDocumentSearchProjection() {
        RecruitmentDocumentSearchProjection doc = RecruitmentDocumentSearchProjection.builder()
                .id(7001L)
                .title("Software Architect Role Guide")
                .documentCategory("APPLICATION_ATTACHMENT")
                .companyId(88L)
                .candidateId(2048L)
                .applicationId(300L)
                .originalFilename("Architect_Guide.pdf")
                .mimeType("application/pdf")
                .fileSize(1048576L)
                .verificationStatus("VERIFIED")
                .isActive(true)
                .isPublic(true)
                .contentSummary("Comprehensive guide and interview expectations for software architect candidates.")
                .updatedAt(LocalDateTime.now())
                .build();

        SearchDocumentEnvelope envelope = documentMapper.toDocument(doc);

        assertThat(envelope.getId()).isEqualTo("document:7001");
        assertThat(envelope.getEntityType()).isEqualTo(SearchEntityType.DOCUMENT);
        assertThat(envelope.getSourceId()).isEqualTo(7001L);
        assertThat(envelope.getCompanyId()).isEqualTo(88L);
        assertThat(envelope.getTitle()).isEqualTo("Software Architect Role Guide");
        assertThat(envelope.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(envelope.getContent()).contains("Software Architect Role Guide", "APPLICATION_ATTACHMENT", "Comprehensive guide");
        assertThat(envelope.getAttributes())
                .containsEntry("documentCategory", "APPLICATION_ATTACHMENT")
                .containsEntry("originalFilename", "Architect_Guide.pdf")
                .containsEntry("mimeType", "application/pdf")
                .containsEntry("fileSize", 1048576L)
                .containsEntry("verificationStatus", "VERIFIED")
                .containsEntry("candidateId", 2048L)
                .containsEntry("applicationId", 300L)
                .containsEntry("isActive", true)
                .containsEntry("isPublic", true);
    }
}

