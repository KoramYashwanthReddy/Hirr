package com.hyrrapp.search.index.multitenant;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 11: Tenant Context & Multi-Tenant Isolation Validator Test")
class TenantContextValidatorTest {

    private TenantContextValidator validator;

    @BeforeEach
    void setUp() {
        validator = new TenantContextValidator();
    }

    @Test
    @DisplayName("Company ID: Valid positive company ID passes validation")
    void testValidateCompanyId_valid() {
        assertThatCode(() -> validator.validateCompanyId(42L)).doesNotThrowAnyException();
        assertThatCode(() -> validator.validateCompanyId(1L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Company ID: Null or non-positive company ID is rejected")
    void testValidateCompanyId_invalid() {
        assertThatThrownBy(() -> validator.validateCompanyId(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant companyId must not be null");

        assertThatThrownBy(() -> validator.validateCompanyId(0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant companyId must be a positive integer");

        assertThatThrownBy(() -> validator.validateCompanyId(-5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant companyId must be a positive integer");
    }

    @Test
    @DisplayName("Tenant String: Valid alphanumeric tenant partition strings pass validation")
    void testValidateTenantString_valid() {
        assertThatCode(() -> validator.validateTenantString("tenant_42")).doesNotThrowAnyException();
        assertThatCode(() -> validator.validateTenantString("acme-corp")).doesNotThrowAnyException();
        assertThatCode(() -> validator.validateTenantString("DEFAULT")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Tenant String: Malicious injection strings (wildcards, path traversal, query DSL) are rejected")
    void testValidateTenantString_rejectsInjection() {
        assertThatThrownBy(() -> validator.validateTenantString("*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsafe tenant string format");

        assertThatThrownBy(() -> validator.validateTenantString("../../etc/passwd"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsafe tenant string format");

        assertThatThrownBy(() -> validator.validateTenantString("{\"bool\":{}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsafe tenant string format");

        assertThatThrownBy(() -> validator.validateTenantString("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be null or blank");
    }

    @Test
    @DisplayName("Tenant Boundary: Cross-tenant access between different company IDs is rejected")
    void testEnforceTenantBoundary() {
        // Same company passes
        assertThatCode(() -> validator.enforceTenantBoundary(42L, 42L)).doesNotThrowAnyException();

        // Cross-tenant access throws SecurityException
        assertThatThrownBy(() -> validator.enforceTenantBoundary(42L, 99L))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("Cross-tenant violation: Authenticated companyId [42] cannot access resource owned by companyId [99]");
    }

    @Test
    @DisplayName("Document Scoping: Tenant-scoped index family requires companyId on envelope")
    void testValidateDocumentTenantScoping() {
        SearchDocumentEnvelope envelopeWithTenant = SearchDocumentEnvelope.builder()
                .id("job:101")
                .entityType(SearchEntityType.JOB)
                .sourceId(101L)
                .companyId(42L)
                .schemaVersion(1)
                .title("Software Engineer")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        // Tenant-scoped JOB passes with companyId
        assertThatCode(() -> validator.validateDocumentTenantScoping(IndexFamily.JOB, envelopeWithTenant))
                .doesNotThrowAnyException();

        // Tenant-scoped JOB without companyId fails
        SearchDocumentEnvelope envelopeNoTenant = SearchDocumentEnvelope.builder()
                .id("job:102")
                .entityType(SearchEntityType.JOB)
                .sourceId(102L)
                .companyId(null)
                .schemaVersion(1)
                .title("Software Engineer")
                .content("Content")
                .visibility(SearchVisibility.PUBLIC)
                .build();

        assertThatThrownBy(() -> validator.validateDocumentTenantScoping(IndexFamily.JOB, envelopeNoTenant))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is tenant-scoped, but document [job:102] is missing mandatory companyId");

        // Non-tenant-scoped CANDIDATE passes without companyId
        assertThatCode(() -> validator.validateDocumentTenantScoping(IndexFamily.CANDIDATE, envelopeNoTenant))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Access Permission: Super admin can access cross-tenant; regular tenant cannot")
    void testIsAccessPermitted() {
        assertThat(validator.isAccessPermitted(42L, 42L, false)).isTrue();
        assertThat(validator.isAccessPermitted(42L, 99L, false)).isFalse();
        assertThat(validator.isAccessPermitted(42L, 99L, true)).isTrue(); // Super admin bypass
        assertThat(validator.isAccessPermitted(null, 99L, false)).isFalse();
    }
}

