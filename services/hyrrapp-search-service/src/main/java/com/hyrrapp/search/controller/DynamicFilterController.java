package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.dynamicfilter.*;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

/**
 * REST API Controller for Module 65: Advanced Dynamic Filters and Multi-Criteria Query Composition.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/filters")
@RequiredArgsConstructor
public class DynamicFilterController {

    private final DynamicFilterService dynamicFilterService;

    /**
     * Discovers authorized filter definitions dynamically for the given search domain.
     */
    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<DynamicFilterDefinitionDto>>> getDefinitions(
            @RequestParam(required = false, defaultValue = "JOB") String domain,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchEntityType entityType = parseDomain(domain);
        List<DynamicFilterDefinitionDto> definitions = dynamicFilterService.getFilterDefinitions(entityType, principal);
        return ResponseEntity.ok(ApiResponse.success("Dynamic filter definitions retrieved successfully", definitions));
    }

    /**
     * Validates a dynamic filter composition tree against depth, rule limits, operators, and permissions.
     */
    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<DynamicFilterPreviewDto>> validate(
            @RequestBody DynamicFilterRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        DynamicFilterPreviewDto preview = dynamicFilterService.validate(request, principal);
        if (!preview.isValid()) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    "Dynamic filter validation failed: " + String.join("; ", preview.getValidationMessages()),
                    "FILTER_VALIDATION_ERROR"
            ));
        }
        return ResponseEntity.ok(ApiResponse.success("Filter expression is valid", preview));
    }

    /**
     * Previews the human-readable expression and compiled Boolean query of a dynamic filter composition.
     */
    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<DynamicFilterPreviewDto>> preview(
            @RequestBody DynamicFilterRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        DynamicFilterPreviewDto preview = dynamicFilterService.preview(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Filter preview generated successfully", preview));
    }

    /**
     * Executes a dynamic filter search request, applying multi-criteria compositions across the target domain.
     */
    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<GlobalSearchResponse>> execute(
            @RequestBody DynamicFilterRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            GlobalSearchResponse response = dynamicFilterService.execute(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Search executed successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Dynamic filter execution error: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_FILTER_REQUEST"));
        }
    }

    /**
     * Retrieves dynamic facet counts and distribution for the specified domain and active filter criteria.
     */
    @PostMapping("/facets")
    public ResponseEntity<ApiResponse<List<DynamicFacetResultDto>>> getFacets(
            @RequestBody(required = false) DynamicFilterRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        List<DynamicFacetResultDto> facets = dynamicFilterService.getFacets(
                request != null ? request : new DynamicFilterRequest(),
                principal
        );
        return ResponseEntity.ok(ApiResponse.success("Dynamic facets retrieved successfully", facets));
    }

    private SearchEntityType parseDomain(String domain) {
        if (domain == null || domain.isBlank()) {
            return SearchEntityType.JOB;
        }
        try {
            return SearchEntityType.valueOf(domain.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return SearchEntityType.JOB;
        }
    }
}

