package com.hyrrapp.search.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.dto.CategoryResultDto;
import com.hyrrapp.search.navigation.FacetGroupDto;
import com.hyrrapp.search.orchestration.DomainExecutionSummary;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import com.hyrrapp.search.planning.SearchQueryPlanDiagnosticsDto;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainExecutionDiagnosticsDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Typed response contract for POST /api/v1/search (Modules 18, 22 & 23).
 * Never exposes internal OpenSearch JSON structures, physical index names, or JPA entities.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnifiedSearchResponse {

    /**
     * API contract version of this response (default: "v1").
     */
    @Builder.Default
    private String apiVersion = "v1";

    /**
     * Request correlation identifier linking client request and server audit logs.
     */
    private String correlationId;

    /**
     * Sanitized search query executed by the backend.
     */
    private String query;

    /**
     * Approved canonical entity types evaluated in this request.
     */
    private List<String> requestedEntityTypes;

    /**
     * Explicit execution outcome status (SUCCESS, PARTIAL_SUCCESS, ENGINE_UNAVAILABLE).
     */
    private SearchExecutionStatus executionStatus;

    /**
     * True when one or more requested domains failed, timed out, or were skipped while at least one domain succeeded.
     */
    private Boolean partialResults;

    /**
     * Sum of matching records across successfully executed categories.
     */
    private Long totalCount;

    /**
     * Number of deduplicated, blended items returned in {@code blendedResults} on the current page.
     */
    private Integer blendedResultCount;

    /**
     * Whether totalCount is exact across all evaluated categories (false when capped by max_result_window or when partialResults is true).
     */
    private Boolean countExact;

    /**
     * Whether additional pages of results exist in at least one evaluated category.
     */
    private Boolean hasMore;

    /**
     * 0-indexed page number applied.
     */
    private int page;

    /**
     * Bounded page size applied.
     */
    private int size;

    /**
     * Validated canonical sort key applied.
     */
    private String sort;

    /**
     * Primary sort direction applied ("ASC" or "DESC").
     */
    private String sortDirection;

    /**
     * Sanitized map of applied filter fields.
     */
    private Map<String, Object> appliedFilters;

    /**
     * Computed facet groups keyed by approved public facet key (populated when facets are requested).
     */
    private Map<String, FacetGroupDto> facets;

    /**
     * Per-domain execution outcomes keyed by canonical entity type code ("job", "company", "candidate", "document").
     */
    private Map<String, DomainExecutionSummary> domainOutcomes;

    /**
     * Safe, non-sensitive execution planning diagnostics (Module 24).
     */
    private SearchQueryPlanDiagnosticsDto planDiagnostics;

    /**
     * Transparent cross-domain deduplication, ranking, and diversification diagnostics (Module 29).
     */
    private CrossDomainExecutionDiagnosticsDto crossDomainDiagnostics;

    /**
     * Deterministically blended and deduplicated universal search hits across participating domains.
     */
    private List<UniversalSearchHitDto> blendedResults;

    /**
     * Categorized search results keyed by canonical entity category (e.g. "jobs", "companies", "candidates").
     */
    private Map<String, CategoryResultDto> categories;

    /**
     * Deterministic natural-language query interpretation (Module 62).
     */
    private com.hyrrapp.search.naturallanguage.DeterministicQueryInterpretationDto interpretation;
}

