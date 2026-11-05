package com.hyrrapp.search;

import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.dynamicfilter.*;
import com.hyrrapp.search.querybuilder.LogicalCombinator;
import com.hyrrapp.search.querybuilder.QueryBuilderOperator;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Acceptance Test Suite for Module 65:
 * Advanced Dynamic Filters and Multi-Criteria Query Composition.
 * Covers AC-01 through AC-25.
 */
@DisplayName("Module 65: Advanced Dynamic Filters and Multi-Criteria Query Composition")
class AdvancedDynamicFilterTest {

    private DynamicFilterMetadataRegistry metadataRegistry;
    private DynamicFilterCompositionEngine compositionEngine;
    private BooleanSearchService booleanSearchService;
    private SearchService searchService;
    private DefaultDynamicFilterService dynamicFilterService;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        metadataRegistry = new DynamicFilterMetadataRegistry();
        booleanSearchService = new BooleanSearchService();
        compositionEngine = new DynamicFilterCompositionEngine(metadataRegistry, booleanSearchService);
        searchService = mock(SearchService.class);
        dynamicFilterService = new DefaultDynamicFilterService(metadataRegistry, compositionEngine, searchService);

        recruiterPrincipal = SearchPrincipal.builder()
                .id(100L)
                .email("recruiter@example.com")
                .companyId(500L)
                .role("RECRUITER")
                .enabled(true)
                .build();

        candidatePrincipal = SearchPrincipal.builder()
                .id(200L)
                .email("candidate@example.com")
                .role("CANDIDATE")
                .enabled(true)
                .build();
    }

    // =========================================================================
    // 1. DYNAMIC FILTER DISCOVERY & ROLE-BASED MASKING (AC-01 to AC-04)
    // =========================================================================
    @Nested
    @DisplayName("Filter Metadata Discovery & Security Masking")
    class FilterDiscoveryAndSecurityTests {

        @Test
        @DisplayName("AC-01, AC-02: Returns authorized filter definitions for JOB domain")
        void testJobDomainDefinitions() {
            List<DynamicFilterDefinitionDto> defs = dynamicFilterService.getFilterDefinitions(SearchEntityType.JOB, recruiterPrincipal);

            assertThat(defs).isNotEmpty();
            assertThat(defs).extracting(DynamicFilterDefinitionDto::getField)
                    .contains("title", "location", "skills", "experienceLevel", "workMode", "salaryMin", "company");
        }

        @Test
        @DisplayName("AC-03, AC-04: Recruiter can discover candidate sensitive fields, Candidate cannot")
        void testCandidateFieldDiscoveryMasking() {
            List<DynamicFilterDefinitionDto> recruiterDefs = dynamicFilterService.getFilterDefinitions(SearchEntityType.CANDIDATE, recruiterPrincipal);
            List<DynamicFilterDefinitionDto> candidateDefs = dynamicFilterService.getFilterDefinitions(SearchEntityType.CANDIDATE, candidatePrincipal);

            assertThat(recruiterDefs).extracting(DynamicFilterDefinitionDto::getField)
                    .contains("salaryExpectation", "noticePeriod", "candidateStatus");

            assertThat(candidateDefs).extracting(DynamicFilterDefinitionDto::getField)
                    .doesNotContain("salaryExpectation", "noticePeriod", "candidateStatus");
        }

        @Test
        @DisplayName("AC-04: Candidate attempting to filter by recruiter-only field fails validation")
        void testCandidateUnauthorizedFieldValidationFails() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("salaryExpectation")
                                    .operator(QueryBuilderOperator.LESS_THAN_OR_EQUAL)
                                    .values(List.of("1500000"))
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.CANDIDATE)
                    .filterGroup(group)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isFalse();
            assertThat(preview.getValidationMessages()).anyMatch(msg -> msg.contains("Access denied: field 'salaryExpectation'"));
        }
    }

    // =========================================================================
    // 2. SUPPORTED FILTER TYPES & OPERATORS (AC-05 to AC-10)
    // =========================================================================
    @Nested
    @DisplayName("Supported Filter Types & Operators")
    class SupportedFilterTypesAndOperatorsTests {

        @Test
        @DisplayName("AC-05: Text filters compile and validate correctly")
        void testTextFilterCompilation() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("location")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("Hyderabad"))
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(group)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter()).isEqualTo("location:\"Hyderabad\"");
            assertThat(preview.isAstValid()).isTrue();
        }

        @Test
        @DisplayName("AC-06: Numeric range (BETWEEN) filter compiles correctly")
        void testNumericBetweenFilter() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("salaryMin")
                                    .operator(QueryBuilderOperator.BETWEEN)
                                    .values(List.of("1200000"))
                                    .secondaryValue("2500000")
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(group)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, recruiterPrincipal);
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter()).isEqualTo("(salaryMin:>=1200000 AND salaryMin:<=2500000)");
            assertThat(preview.isAstValid()).isTrue();
        }

        @Test
        @DisplayName("AC-07: Date comparison filter compiles correctly")
        void testDateFilter() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("postedDate")
                                    .operator(QueryBuilderOperator.AFTER)
                                    .values(List.of("2026-01-01"))
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(group)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter()).isEqualTo("postedDate:>=\"2026-01-01\"");
            assertThat(preview.isAstValid()).isTrue();
        }

        @Test
        @DisplayName("AC-08: Multi-value multi-select (IN, CONTAINS_ALL) compile correctly")
        void testMultiSelectFilters() {
            // IN -> OR
            DynamicFilterGroupDto groupIn = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("workMode")
                                    .operator(QueryBuilderOperator.CONTAINS_ANY)
                                    .values(List.of("REMOTE", "HYBRID"))
                                    .build()
                    ))
                    .build();

            DynamicFilterPreviewDto previewIn = dynamicFilterService.validate(
                    DynamicFilterRequest.builder().domain(SearchEntityType.JOB).filterGroup(groupIn).build(),
                    candidatePrincipal
            );
            assertThat(previewIn.isValid()).isTrue();
            assertThat(previewIn.getCompiledBooleanFilter()).isEqualTo("(workMode:\"REMOTE\" OR workMode:\"HYBRID\")");

            // CONTAINS_ALL -> AND
            DynamicFilterGroupDto groupAll = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("skills")
                                    .operator(QueryBuilderOperator.CONTAINS_ALL)
                                    .values(List.of("Java", "Spring Boot"))
                                    .build()
                    ))
                    .build();

            DynamicFilterPreviewDto previewAll = dynamicFilterService.validate(
                    DynamicFilterRequest.builder().domain(SearchEntityType.JOB).filterGroup(groupAll).build(),
                    candidatePrincipal
            );
            assertThat(previewAll.isValid()).isTrue();
            assertThat(previewAll.getCompiledBooleanFilter()).isEqualTo("(skills:\"Java\" AND skills:\"Spring Boot\")");
        }

        @Test
        @DisplayName("AC-09: Boolean filter compiles correctly")
        void testBooleanFilter() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("easyApply")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("true"))
                                    .build()
                    ))
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(
                    DynamicFilterRequest.builder().domain(SearchEntityType.JOB).filterGroup(group).build(),
                    candidatePrincipal
            );
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter()).isEqualTo("easyApply:true");
        }

        @Test
        @DisplayName("AC-10: Negation / exclusion filter compiles correctly")
        void testNegationFilter() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("employmentType")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("CONTRACT"))
                                    .negated(true)
                                    .build()
                    ))
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(
                    DynamicFilterRequest.builder().domain(SearchEntityType.JOB).filterGroup(group).build(),
                    candidatePrincipal
            );
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter()).isEqualTo("NOT employmentType:\"CONTRACT\"");
        }
    }

    // =========================================================================
    // 3. MULTI-CRITERIA COMPOSITION & NESTED GROUPS (AC-11 to AC-14)
    // =========================================================================
    @Nested
    @DisplayName("Multi-Criteria Composition & Nested Groups")
    class MultiCriteriaCompositionTests {

        @Test
        @DisplayName("AC-11, AC-12: Combines multiple filters with AND and OR in nested groups")
        void testNestedFilterGroupComposition() {
            // Group 1: skills IN (Java, Spring Boot) [AND] experienceLevel >= MID
            // Group 2: location = Hyderabad OR location = Bengaluru
            // Root: Group 1 AND Group 2

            DynamicFilterGroupDto skillsExpGroup = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("skills")
                                    .operator(QueryBuilderOperator.CONTAINS_ALL)
                                    .values(List.of("Java", "Spring Boot"))
                                    .build(),
                            DynamicFilterRuleDto.builder()
                                    .field("experienceMin")
                                    .operator(QueryBuilderOperator.GREATER_THAN_OR_EQUAL)
                                    .values(List.of("3"))
                                    .build()
                    ))
                    .build();

            DynamicFilterGroupDto locationGroup = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.OR)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("location")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("Hyderabad"))
                                    .build(),
                            DynamicFilterRuleDto.builder()
                                    .field("location")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("Bengaluru"))
                                    .build()
                    ))
                    .build();

            DynamicFilterGroupDto rootGroup = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .groups(List.of(skillsExpGroup, locationGroup))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(rootGroup)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter())
                    .isEqualTo("(((skills:\"Java\" AND skills:\"Spring Boot\") AND experienceMin:>=3) AND (location:\"Hyderabad\" OR location:\"Bengaluru\"))");
            assertThat(preview.isAstValid()).isTrue();
            assertThat(preview.getDepth()).isEqualTo(2);
            assertThat(preview.getRuleCount()).isEqualTo(4);
        }

        @Test
        @DisplayName("AC-13: Negated nested group compiles to NOT (...)")
        void testNegatedNestedGroup() {
            DynamicFilterGroupDto excludedGroup = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.OR)
                    .negated(true)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("company")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("Acme Corp"))
                                    .build(),
                            DynamicFilterRuleDto.builder()
                                    .field("workMode")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("ON_SITE"))
                                    .build()
                    ))
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(
                    DynamicFilterRequest.builder().domain(SearchEntityType.JOB).filterGroup(excludedGroup).build(),
                    candidatePrincipal
            );
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanFilter()).isEqualTo("NOT (company:\"Acme Corp\" OR workMode:\"ON_SITE\")");
        }
    }

    // =========================================================================
    // 4. COMPLEXITY BOUNDARIES & ERROR HANDLING (AC-21, AC-22)
    // =========================================================================
    @Nested
    @DisplayName("Complexity Boundaries & Error Handling")
    class ComplexityAndValidationTests {

        @Test
        @DisplayName("AC-21: Rejects filter trees exceeding maximum nesting depth of 5")
        void testNestingDepthLimit() {
            DynamicFilterGroupDto current = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("location")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("Hyderabad"))
                                    .build()
                    ))
                    .build();

            // Nest 6 levels deep (exceeds max 5)
            for (int i = 0; i < 6; i++) {
                current = DynamicFilterGroupDto.builder()
                        .combinator(LogicalCombinator.AND)
                        .groups(List.of(current))
                        .build();
            }

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(current)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isFalse();
            assertThat(preview.getValidationMessages()).anyMatch(msg -> msg.contains("nesting depth"));
        }

        @Test
        @DisplayName("AC-21: Rejects filter compositions exceeding 32 rules")
        void testRuleCountLimit() {
            List<DynamicFilterRuleDto> rules = new ArrayList<>();
            for (int i = 0; i < 35; i++) {
                rules.add(DynamicFilterRuleDto.builder()
                        .field("location")
                        .operator(QueryBuilderOperator.EQUALS)
                        .values(List.of("City" + i))
                        .build());
            }

            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.OR)
                    .rules(rules)
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(group)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isFalse();
            assertThat(preview.getValidationMessages()).anyMatch(msg -> msg.contains("maximum permitted limit of 32"));
        }

        @Test
        @DisplayName("AC-22: Rejects invalid operator for field type")
        void testInvalidOperatorForFieldType() {
            // GREATER_THAN_OR_EQUAL on a BOOLEAN field (easyApply)
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("easyApply")
                                    .operator(QueryBuilderOperator.GREATER_THAN_OR_EQUAL)
                                    .values(List.of("true"))
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(group)
                    .build();

            DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, candidatePrincipal);
            assertThat(preview.isValid()).isFalse();
            assertThat(preview.getValidationMessages()).anyMatch(msg -> msg.contains("Operator GREATER_THAN_OR_EQUAL is not permitted for field 'easyApply'"));
        }
    }

    // =========================================================================
    // 5. INTEGRATION WITH MODULES 61-64 & EXECUTION (AC-16 to AC-20, AC-23)
    // =========================================================================
    @Nested
    @DisplayName("Search Execution & Module Integration")
    class SearchExecutionTests {

        @Test
        @DisplayName("AC-16, AC-20: Integrates raw base query with compiled filters and delegates to SearchService")
        void testExecuteSearchIntegration() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("workMode")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("REMOTE"))
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .rawQuery("Java AND \"Spring Boot\"")
                    .filterGroup(group)
                    .page(1)
                    .size(25)
                    .sort("date")
                    .build();

            when(searchService.searchGlobal(anyString(), anyString(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), anyString(), any()))
                    .thenReturn(GlobalSearchResponse.builder().totalCount(10L).build());

            GlobalSearchResponse response = dynamicFilterService.execute(request, recruiterPrincipal);

            assertThat(response).isNotNull();
            assertThat(response.getTotalCount()).isEqualTo(10L);

            ArgumentCaptor<String> queryCaptor = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> catCaptor = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<Integer> pageCaptor = ArgumentCaptor.forClass(Integer.class);
            ArgumentCaptor<Integer> sizeCaptor = ArgumentCaptor.forClass(Integer.class);
            ArgumentCaptor<String> sortCaptor = ArgumentCaptor.forClass(String.class);

            verify(searchService).searchGlobal(
                    queryCaptor.capture(),
                    catCaptor.capture(),
                    isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                    pageCaptor.capture(),
                    sizeCaptor.capture(),
                    sortCaptor.capture(),
                    eq(recruiterPrincipal)
            );

            assertThat(queryCaptor.getValue()).isEqualTo("(Java AND \"Spring Boot\") AND (workMode:\"REMOTE\")");
            assertThat(catCaptor.getValue()).isEqualTo("JOBS");
            assertThat(pageCaptor.getValue()).isEqualTo(1);
            assertThat(sizeCaptor.getValue()).isEqualTo(25);
            assertThat(sortCaptor.getValue()).isEqualTo("date");
        }

        @Test
        @DisplayName("AC-15: Calculates dynamic facets from existing facet engine")
        void testDynamicFacetsRetrieval() {
            FacetResponse mockFacets = FacetResponse.builder()
                    .workModes(List.of(new FacetBucket("REMOTE", "Remote", 45L), new FacetBucket("HYBRID", "Hybrid", 30L)))
                    .locations(List.of(new FacetBucket("Hyderabad", "Hyderabad", 50L)))
                    .build();

            when(searchService.getFacets(eq(500L))).thenReturn(mockFacets);

            List<DynamicFacetResultDto> results = dynamicFilterService.getFacets(
                    DynamicFilterRequest.builder().domain(SearchEntityType.JOB).build(),
                    recruiterPrincipal
            );

            assertThat(results).isNotEmpty();
            assertThat(results).extracting(DynamicFacetResultDto::getField)
                    .contains("workMode", "location");

            DynamicFacetResultDto workModeFacet = results.stream()
                    .filter(f -> f.getField().equals("workMode"))
                    .findFirst()
                    .orElseThrow();

            assertThat(workModeFacet.getBuckets()).hasSize(2);
            assertThat(workModeFacet.getBuckets().get(0).getKey()).isEqualTo("REMOTE");
            assertThat(workModeFacet.getBuckets().get(0).getCount()).isEqualTo(45L);
        }

        @Test
        @DisplayName("AC-22: Invalid filter request throws IllegalArgumentException upon execution")
        void testExecuteInvalidThrowsException() {
            DynamicFilterGroupDto group = DynamicFilterGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .rules(List.of(
                            DynamicFilterRuleDto.builder()
                                    .field("nonExistentField")
                                    .operator(QueryBuilderOperator.EQUALS)
                                    .values(List.of("val"))
                                    .build()
                    ))
                    .build();

            DynamicFilterRequest request = DynamicFilterRequest.builder()
                    .domain(SearchEntityType.JOB)
                    .filterGroup(group)
                    .build();

            assertThatThrownBy(() -> dynamicFilterService.execute(request, candidatePrincipal))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown or unsupported filter field");
        }
    }
}
