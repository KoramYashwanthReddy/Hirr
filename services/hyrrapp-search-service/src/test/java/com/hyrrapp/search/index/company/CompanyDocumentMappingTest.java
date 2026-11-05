package com.hyrrapp.search.index.company;

import com.hyrrapp.search.document.CompanySearchDocumentMapper;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.model.CompanySearchProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 09: Company Document Mapping and Normalization Test")
class CompanyDocumentMappingTest {

    private CompanySearchDocumentMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CompanySearchDocumentMapper();
    }

    @Test
    @DisplayName("Complete Mapping: Verified active company maps to canonical envelope with structured attributes")
    void testCompleteMapping() {
        LocalDateTime now = LocalDateTime.now();
        CompanySearchProjection projection = CompanySearchProjection.builder()
                .id(2001L)
                .name("Acme Cloud Solutions")
                .industry("Cloud Computing")
                .location("Hyderabad, India")
                .description("Leading provider of enterprise cloud infrastructure and modern search platforms.")
                .website("https://acmecloud.example.com")
                .sizeRange("500-1000")
                .logoUrl("https://cdn.example.com/acme.png")
                .activeJobsCount(24)
                .verified(true)
                .status("ACTIVE")
                .updatedAt(now)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getId()).isEqualTo("company:2001");
        assertThat(doc.getEntityType()).isEqualTo(SearchEntityType.COMPANY);
        assertThat(doc.getSourceId()).isEqualTo(2001L);
        assertThat(doc.getCompanyId()).isEqualTo(2001L); // Company is its own owning organization
        assertThat(doc.getSchemaVersion()).isEqualTo(1);
        assertThat(doc.getTitle()).isEqualTo("Acme Cloud Solutions");
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.PUBLIC);
        assertThat(doc.getContent()).contains("Acme Cloud Solutions", "Cloud Computing", "Hyderabad, India", "enterprise cloud infrastructure");
        assertThat(doc.getSourceUpdatedAt()).isEqualTo(now);

        assertThat(doc.getAttributes())
                .containsEntry("industry", "Cloud Computing")
                .containsEntry("location", "Hyderabad, India")
                .containsEntry("website", "https://acmecloud.example.com")
                .containsEntry("sizeRange", "500-1000")
                .containsEntry("logoUrl", "https://cdn.example.com/acme.png")
                .containsEntry("activeJobsCount", 24)
                .containsEntry("verified", true)
                .containsEntry("status", "ACTIVE");
    }

    @Test
    @DisplayName("Status & Visibility: Unverified active company maps to COMPANY_INTERNAL visibility")
    void testStatusAndVisibility_unverifiedActive_mapsToCompanyInternal() {
        CompanySearchProjection projection = CompanySearchProjection.builder()
                .id(2002L)
                .name("Startup In Progress")
                .verified(false) // unverified
                .status("ACTIVE")
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
    }

    @Test
    @DisplayName("Status & Visibility: Verified but pending/inactive company maps to COMPANY_INTERNAL visibility")
    void testStatusAndVisibility_verifiedInactive_mapsToCompanyInternal() {
        CompanySearchProjection projection = CompanySearchProjection.builder()
                .id(2003L)
                .name("Pending Approval Corp")
                .verified(true)
                .status("PENDING") // non-active
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL);
    }

    @Test
    @DisplayName("Status & Visibility: Deleted or archived company maps to DELETED visibility")
    void testStatusAndVisibility_deletedOrArchived_mapsToDeleted() {
        CompanySearchProjection deletedProjection = CompanySearchProjection.builder()
                .id(2004L)
                .name("Defunct Corp")
                .verified(true)
                .status("DELETED")
                .build();

        SearchDocumentEnvelope docDeleted = mapper.toDocument(deletedProjection);
        assertThat(docDeleted.getVisibility()).isEqualTo(SearchVisibility.DELETED);

        CompanySearchProjection archivedProjection = CompanySearchProjection.builder()
                .id(2005L)
                .name("Acquired Inc")
                .verified(true)
                .status("ARCHIVED")
                .build();

        SearchDocumentEnvelope docArchived = mapper.toDocument(archivedProjection);
        assertThat(docArchived.getVisibility()).isEqualTo(SearchVisibility.DELETED);
    }

    @Test
    @DisplayName("Null Safety: Null attributes default safely to empty strings or zeroes")
    void testNullAttributeSafety() {
        CompanySearchProjection minimal = CompanySearchProjection.builder()
                .id(2006L)
                .name(null)
                .industry(null)
                .location(null)
                .description(null)
                .website(null)
                .sizeRange(null)
                .logoUrl(null)
                .activeJobsCount(null)
                .verified(null)
                .status(null)
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(minimal);

        assertThat(doc.getTitle()).isEqualTo("Unnamed Organization");
        assertThat(doc.getContent()).isEmpty();
        assertThat(doc.getVisibility()).isEqualTo(SearchVisibility.COMPANY_INTERNAL); // null verified = false
        assertThat(doc.getAttributes())
                .containsEntry("industry", "")
                .containsEntry("location", "")
                .containsEntry("website", "")
                .containsEntry("sizeRange", "")
                .containsEntry("logoUrl", "")
                .containsEntry("activeJobsCount", 0)
                .containsEntry("verified", false)
                .containsEntry("status", "ACTIVE");
    }

    @Test
    @DisplayName("Data Minimization: Sensitive internal registration or financial fields are absent")
    void testDataMinimization_excludesSensitiveFields() {
        CompanySearchProjection projection = CompanySearchProjection.builder()
                .id(2007L)
                .name("FinTech Bank Ltd")
                .industry("Banking")
                .verified(true)
                .status("ACTIVE")
                .build();

        SearchDocumentEnvelope doc = mapper.toDocument(projection);

        assertThat(doc.getAttributes().keySet()).doesNotContain(
                "taxId", "gstin", "cin", "pan", "ssn", "ein",
                "bankAccount", "verificationNotes", "incorporationCertificate",
                "invitationToken", "billingNotes", "password", "secret"
        );
    }

    @Test
    @DisplayName("Validation: Null projection or null id throws NullPointerException")
    void testNullValidation() {
        assertThatThrownBy(() -> mapper.toDocument(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("CompanySearchProjection must not be null");

        CompanySearchProjection noId = CompanySearchProjection.builder().name("No ID").build();
        assertThatThrownBy(() -> mapper.toDocument(noId))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Company id must not be null");
    }
}

