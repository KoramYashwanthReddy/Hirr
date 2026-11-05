package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.querybuilder.*;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@Slf4j
@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class QueryBuilderController {

    private final QueryBuilderFieldRegistry fieldRegistry;
    private final QueryBuilderCompilerAndValidator compilerAndValidator;
    private final SavedSearchQueryService savedSearchQueryService;
    private final SearchService searchService;

    // =========================================================================
    // 1. QUERY BUILDER METADATA, VALIDATION, AND PREVIEW
    // =========================================================================

    /**
     * Retrieves the authorized searchable field definitions and permitted comparison operators
     * for the specified search domain based on the caller's role.
     */
    @GetMapping("/query-builder/fields")
    public ResponseEntity<ApiResponse<List<SearchableFieldDescriptorDto>>> getSearchableFields(
            @RequestParam(required = false, defaultValue = "JOB", name = "domain") String domain,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        List<SearchableFieldDescriptorDto> fields = fieldRegistry.getAuthorizedFields(domain, principal);
        return ResponseEntity.ok(ApiResponse.success("Searchable fields retrieved successfully", fields));
    }

    /**
     * Validates a complete structured query builder expression against syntax, depth limits, and permissions.
     */
    @PostMapping("/query-builder/validate")
    public ResponseEntity<ApiResponse<QueryBuilderPreviewDto>> validateStructuredQuery(
            @RequestBody StructuredQueryBuilderRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        QueryBuilderPreviewDto preview = compilerAndValidator.preview(request, principal);
        if (!preview.isValid()) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    "Validation failed: " + String.join("; ", preview.getValidationMessages()),
                    "QUERY_VALIDATION_ERROR"
            ));
        }
        return ResponseEntity.ok(ApiResponse.success("Structured query is valid", preview));
    }

    /**
     * Generates a preview of the structured query: human-readable expression and compiled Boolean query.
     */
    @PostMapping("/query-builder/preview")
    public ResponseEntity<ApiResponse<QueryBuilderPreviewDto>> previewStructuredQuery(
            @RequestBody StructuredQueryBuilderRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        QueryBuilderPreviewDto preview = compilerAndValidator.preview(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Query preview generated successfully", preview));
    }

    /**
     * Executes a visual query builder request directly without saving.
     */
    @PostMapping("/query-builder/execute")
    public ResponseEntity<ApiResponse<GlobalSearchResponse>> executeStructuredQuery(
            @RequestBody StructuredQueryBuilderRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        compilerAndValidator.validate(request, principal);
        String compiledBoolean = compilerAndValidator.compileToBooleanQuery(request.getRootGroup(), request.getDomain());

        String cat = (request.getDomain() != null && !request.getDomain().equalsIgnoreCase("ALL"))
                ? request.getDomain().toUpperCase(Locale.ROOT) : null;
        int page = request.getPage() != null ? request.getPage() : 0;
        int size = request.getSize() != null ? request.getSize() : 20;
        String sort = request.getSort() != null ? request.getSort() : "relevance";

        GlobalSearchResponse response = searchService.searchGlobal(
                compiledBoolean, cat, null, null, null,
                null, null, null, null, null,
                page, size, sort, principal
        );

        return ResponseEntity.ok(ApiResponse.success("Structured query executed successfully", response));
    }

    // =========================================================================
    // 2. SAVED QUERY EXPRESSIONS MANAGEMENT
    // =========================================================================

    /**
     * Saves a reusable search expression for the authenticated user and tenant.
     */
    @PostMapping("/saved-queries")
    public ResponseEntity<ApiResponse<SavedSearchQueryDto>> saveQuery(
            @RequestBody SaveSearchQueryCommand command,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SavedSearchQueryDto saved = savedSearchQueryService.saveQuery(principal, command);
        return ResponseEntity.ok(ApiResponse.success("Search query saved successfully", saved));
    }

    /**
     * Lists accessible saved queries for the caller (personal + organization shared).
     */
    @GetMapping("/saved-queries")
    public ResponseEntity<ApiResponse<List<SavedSearchQueryDto>>> listSavedQueries(
            @RequestParam(required = false, name = "domain") String domain,
            @RequestParam(required = false, name = "label") String label,
            @RequestParam(required = false, defaultValue = "0", name = "page") int page,
            @RequestParam(required = false, defaultValue = "20", name = "size") int size,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<SavedSearchQueryDto> result = savedSearchQueryService.listSavedQueries(principal, domain, label, pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Saved queries retrieved successfully", result.getContent()));
    }

    /**
     * Retrieves a single saved query definition by ID.
     */
    @GetMapping("/saved-queries/{id}")
    public ResponseEntity<ApiResponse<SavedSearchQueryDto>> getSavedQuery(
            @PathVariable("id") String queryId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SavedSearchQueryDto dto = savedSearchQueryService.getSavedQuery(principal, queryId);
        return ResponseEntity.ok(ApiResponse.success("Saved query retrieved successfully", dto));
    }

    /**
     * Updates an existing saved search query definition.
     */
    @PutMapping("/saved-queries/{id}")
    public ResponseEntity<ApiResponse<SavedSearchQueryDto>> updateSavedQuery(
            @PathVariable("id") String queryId,
            @RequestBody UpdateSearchQueryCommand command,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SavedSearchQueryDto updated = savedSearchQueryService.updateSavedQuery(principal, queryId, command);
        return ResponseEntity.ok(ApiResponse.success("Saved query updated successfully", updated));
    }

    /**
     * Duplicates an existing saved query.
     */
    @PostMapping("/saved-queries/{id}/duplicate")
    public ResponseEntity<ApiResponse<SavedSearchQueryDto>> duplicateSavedQuery(
            @PathVariable("id") String queryId,
            @RequestParam(required = false, name = "name") String newName,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SavedSearchQueryDto copy = savedSearchQueryService.duplicateSavedQuery(principal, queryId, newName);
        return ResponseEntity.ok(ApiResponse.success("Saved query duplicated successfully", copy));
    }

    /**
     * Deletes a saved search query.
     */
    @DeleteMapping("/saved-queries/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSavedQuery(
            @PathVariable("id") String queryId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        savedSearchQueryService.deleteSavedQuery(principal, queryId);
        return ResponseEntity.ok(ApiResponse.success("Saved query deleted successfully", null));
    }

    /**
     * Executes a saved query, re-validating caller permissions against the stored criteria.
     */
    @PostMapping("/saved-queries/{id}/execute")
    public ResponseEntity<ApiResponse<GlobalSearchResponse>> executeSavedQuery(
            @PathVariable("id") String queryId,
            @RequestParam(required = false, defaultValue = "0", name = "page") Integer page,
            @RequestParam(required = false, defaultValue = "20", name = "size") Integer size,
            @RequestParam(required = false, defaultValue = "relevance", name = "sort") String sort,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        GlobalSearchResponse response = savedSearchQueryService.executeSavedQueryAsGlobal(principal, queryId, page, size, sort);
        return ResponseEntity.ok(ApiResponse.success("Saved search query executed successfully", response));
    }
}

