package com.hyrrapp.search.api;

import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 18 — UnifiedSearchRequestValidator Unit Tests")
class UnifiedSearchRequestValidatorTest {

    private UnifiedSearchRequestValidator validator;

    @BeforeEach
    void setUp() {
        SearchEntityRegistry registry = new SearchEntityRegistry();
        validator = new UnifiedSearchRequestValidator(registry);
    }

    @Test
    @DisplayName("Valid request with query, entityTypes, and filters succeeds and normalizes whitespace")
    void testValidate_ValidRequest() {
        UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                .query("  Senior   Java   Architect  ")
                .entityTypes(List.of("job", "company"))
                .filters(List.of(
                        SearchFilterCriterion.builder().field("workMode").operator("EQ").value("REMOTE").build(),
                        SearchFilterCriterion.builder().field("salaryMin").operator("GTE").value(100000).build()
                ))
                .page(1)
                .size(25)
                .sort("relevance")
                .build();

        ValidatedSearchCriteria criteria = validator.validate(request, null);

        assertThat(criteria.getSanitizedQuery()).isEqualTo("Senior Java Architect");
        assertThat(criteria.getEntityTypes()).containsExactly(SearchEntityType.JOB, SearchEntityType.COMPANY);
        assertThat(criteria.getPage()).isEqualTo(1);
        assertThat(criteria.getSize()).isEqualTo(25);
        assertThat(criteria.getNormalizedFilterMap()).containsEntry("workMode", "REMOTE");
        assertThat(criteria.getNormalizedFilterMap()).containsEntry("salaryMin", 100000);
        assertThat(criteria.getCorrelationId()).isNotBlank();
    }

    @Test
    @DisplayName("Missing or blank query is rejected with SearchRequestValidationException")
    void testValidate_MissingOrBlankQuery() {
        UnifiedSearchRequest nullQueryReq = UnifiedSearchRequest.builder().query(null).build();
        assertThatThrownBy(() -> validator.validate(nullQueryReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("query");
                });

        UnifiedSearchRequest blankQueryReq = UnifiedSearchRequest.builder().query("    ").build();
        assertThatThrownBy(() -> validator.validate(blankQueryReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("query");
                });
    }

    @Test
    @DisplayName("Query exceeding 200 characters is rejected")
    void testValidate_QueryExceedsMaxLength() {
        String oversizedQuery = "a".repeat(201);
        UnifiedSearchRequest request = UnifiedSearchRequest.builder().query(oversizedQuery).build();

        assertThatThrownBy(() -> validator.validate(request, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors().get("query")).contains("200");
                });
    }

    @Test
    @DisplayName("Query containing raw OpenSearch DSL or script tokens is rejected")
    void testValidate_QueryWithRawDslRejected() {
        UnifiedSearchRequest dslReq = UnifiedSearchRequest.builder()
                .query("{\"match_all\": {}}")
                .build();

        assertThatThrownBy(() -> validator.validate(dslReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("query");
                });

        UnifiedSearchRequest scriptReq = UnifiedSearchRequest.builder()
                .query("java _script injection")
                .build();

        assertThatThrownBy(() -> validator.validate(scriptReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("query");
                });
    }

    @Test
    @DisplayName("Unknown entity type or physical index name is rejected")
    void testValidate_UnknownEntityTypeRejected() {
        UnifiedSearchRequest unknownReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job", "hirrapp_jobs_v1"))
                .build();

        assertThatThrownBy(() -> validator.validate(unknownReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("entityTypes");
                });
    }

    @Test
    @DisplayName("Excessive entityTypes collection size (> 5) is rejected")
    void testValidate_ExcessiveEntityTypesRejected() {
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job", "company", "candidate", "document", "content", "extra"))
                .build();

        assertThatThrownBy(() -> validator.validate(req, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("entityTypes");
                });
    }

    @Test
    @DisplayName("Unsupported filter field, operator, or nested object value is rejected")
    void testValidate_InvalidFilterRejected() {
        // 1. Unknown filter field
        UnifiedSearchRequest badFieldReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .filters(List.of(SearchFilterCriterion.builder()
                        .field("unapprovedInternalField")
                        .operator("EQ")
                        .value("secret")
                        .build()))
                .build();

        assertThatThrownBy(() -> validator.validate(badFieldReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("filters.unapprovedInternalField");
                });

        // 2. Unsupported operator
        UnifiedSearchRequest badOpReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .filters(List.of(SearchFilterCriterion.builder()
                        .field("workMode")
                        .operator("REGEX_SCRIPT")
                        .value("REMOTE")
                        .build()))
                .build();

        assertThatThrownBy(() -> validator.validate(badOpReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("filters.workMode.operator");
                });

        // 3. Nested Map value in filter
        UnifiedSearchRequest nestedMapReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .filters(List.of(SearchFilterCriterion.builder()
                        .field("workMode")
                        .operator("EQ")
                        .value(Map.of("$gt", "REMOTE"))
                        .build()))
                .build();

        assertThatThrownBy(() -> validator.validate(nestedMapReq, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKey("filters.workMode.value");
                });
    }

    @Test
    @DisplayName("Excessive filter collection size (> 15) and invalid pagination bounds are rejected")
    void testValidate_ExcessiveFiltersAndPaginationBounds() {
        List<SearchFilterCriterion> tooManyFilters = IntStream.range(0, 16)
                .mapToObj(i -> SearchFilterCriterion.builder().field("location").operator("EQ").value("City" + i).build())
                .toList();

        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("java")
                .filters(tooManyFilters)
                .page(-1)
                .size(500)
                .build();

        assertThatThrownBy(() -> validator.validate(req, null))
                .isInstanceOf(SearchRequestValidationException.class)
                .satisfies(ex -> {
                    SearchRequestValidationException vex = (SearchRequestValidationException) ex;
                    assertThat(vex.getFieldErrors()).containsKeys("filters", "page", "size");
                });
    }

    @Test
    @DisplayName("Client-supplied tenantId cannot override authenticated SearchPrincipal tenant context")
    void testValidate_ClientTenantOverrideRejected() {
        SearchPrincipal recruiterTenant10 = SearchPrincipal.of(100L, "rec@t10.com", "RECRUITER", 10L);

        UnifiedSearchRequest spoofedTenantReq = UnifiedSearchRequest.builder()
                .query("java")
                .entityTypes(List.of("job"))
                .tenantId(99L) // Mismatches recruiter's companyId 10L!
                .build();

        assertThatThrownBy(() -> validator.validate(spoofedTenantReq, recruiterTenant10))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("tenantId cannot override");
    }
}

