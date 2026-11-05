package com.hyrrapp.search.validation;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TenantIsolationValidatorTest {

    private TenantIsolationValidator validator;
    private final String jobWriteAlias = IndexFamily.JOB.getWriteAlias();

    @BeforeEach
    void setUp() {
        CanonicalIndexRegistry registry = new CanonicalIndexRegistry();
        validator = new TenantIsolationValidator(registry);
    }

    @Test
    @DisplayName("Valid tenant document matching target scope produces zero isolation findings")
    void testValidateTenant_ValidTenant() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:401")
                .entityType(SearchEntityType.JOB)
                .sourceId(401L)
                .companyId(1001L)
                .title("Tech Lead")
                .build();

        List<ValidationFinding> findings = validator.validateTenantIsolation(
                "run-1", envelope, IndexFamily.JOB, 1001L, jobWriteAlias
        );

        assertThat(findings).isEmpty();
    }

    @Test
    @DisplayName("Missing companyId for tenant-scoped domain produces CRITICAL finding")
    void testValidateTenant_MissingCompanyId() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:402")
                .entityType(SearchEntityType.JOB)
                .sourceId(402L)
                .companyId(null) // Missing tenant ID!
                .title("Tech Lead")
                .build();

        List<ValidationFinding> findings = validator.validateTenantIsolation(
                "run-1", envelope, IndexFamily.JOB, 1001L, jobWriteAlias
        );

        assertThat(findings).hasSize(1);
        ValidationFinding finding = findings.get(0);
        assertThat(finding.getRuleId()).isEqualTo("RULE_TENANT_MISSING_TENANT_ID");
        assertThat(finding.getSeverity()).isEqualTo(ValidationSeverity.CRITICAL);
        assertThat(finding.getCategory()).isEqualTo(ValidationCategory.TENANT_ISOLATION);
    }

    @Test
    @DisplayName("Cross-tenant leakage produces CRITICAL finding")
    void testValidateTenant_TenantMismatch() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:403")
                .entityType(SearchEntityType.JOB)
                .sourceId(403L)
                .companyId(9999L) // Belongs to different tenant!
                .title("Tech Lead")
                .build();

        List<ValidationFinding> findings = validator.validateTenantIsolation(
                "run-1", envelope, IndexFamily.JOB, 1001L, jobWriteAlias
        );

        assertThat(findings).anyMatch(f -> "RULE_TENANT_ISOLATION_MISMATCH".equals(f.getRuleId()) &&
                f.getSeverity() == ValidationSeverity.CRITICAL);
    }

    @Test
    @DisplayName("Unapproved index routing produces CRITICAL finding")
    void testValidateTenant_UnapprovedIndexRouting() {
        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id("job:404")
                .entityType(SearchEntityType.JOB)
                .sourceId(404L)
                .companyId(1001L)
                .title("Tech Lead")
                .build();

        List<ValidationFinding> findings = validator.validateTenantIsolation(
                "run-1", envelope, IndexFamily.JOB, 1001L, "unapproved-arbitrary-index"
        );

        assertThat(findings).anyMatch(f -> "RULE_TENANT_UNAPPROVED_INDEX_TARGET".equals(f.getRuleId()));
    }
}
