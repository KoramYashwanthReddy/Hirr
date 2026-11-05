package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.*;
import com.hyrrapp.modules.search.saved.service.SavedSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/saved")
@RequiredArgsConstructor
public class SavedSearchController {

    private final SavedSearchService savedSearchService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SavedSearchDto>>> listSavedSearches(
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) Boolean alertEnabled,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Page<SavedSearchDto> result = savedSearchService.listSavedSearches(
                principal,
                domain,
                alertEnabled,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"))
        );
        return ResponseEntity.ok(ApiResponse.success("Saved searches retrieved successfully", result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SavedSearchDto>> createSavedSearch(
            @Valid @RequestBody CreateSavedSearchRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchDto result = savedSearchService.createSavedSearch(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Search saved successfully", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SavedSearchDto>> getSavedSearch(
            @PathVariable("id") String searchId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchDto result = savedSearchService.getSavedSearch(principal, searchId);
        return ResponseEntity.ok(ApiResponse.success("Saved search retrieved successfully", result));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SavedSearchDto>> updateSavedSearch(
            @PathVariable("id") String searchId,
            @Valid @RequestBody UpdateSavedSearchRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchDto result = savedSearchService.updateSavedSearch(principal, searchId, request);
        return ResponseEntity.ok(ApiResponse.success("Saved search updated successfully", result));
    }

    @PostMapping("/{id}/duplicate")
    public ResponseEntity<ApiResponse<SavedSearchDto>> duplicateSavedSearch(
            @PathVariable("id") String searchId,
            @RequestParam(required = false) String name,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchDto result = savedSearchService.duplicateSavedSearch(principal, searchId, name);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Saved search duplicated successfully", result));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSavedSearch(
            @PathVariable("id") String searchId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        savedSearchService.deleteSavedSearch(principal, searchId);
        return ResponseEntity.ok(ApiResponse.success("Saved search deleted successfully", null));
    }

    @PostMapping("/{id}/execute")
    public ResponseEntity<ApiResponse<SavedSearchExecutionResultDto>> executeSavedSearch(
            @PathVariable("id") String searchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchExecutionResultDto result = savedSearchService.executeSavedSearch(
                principal,
                searchId,
                PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Saved search executed successfully", result));
    }

    @PatchMapping("/{id}/alert")
    public ResponseEntity<ApiResponse<SavedSearchDto>> updateAlertConfig(
            @PathVariable("id") String searchId,
            @Valid @RequestBody UpdateSearchAlertRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchDto result = savedSearchService.updateAlertConfig(principal, searchId, request);
        return ResponseEntity.ok(ApiResponse.success("Search alert configuration updated successfully", result));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<Page<AlertExecutionHistoryDto>>> getExecutionHistory(
            @PathVariable("id") String searchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Page<AlertExecutionHistoryDto> result = savedSearchService.getExecutionHistory(
                principal,
                searchId,
                PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Alert execution history retrieved successfully", result));
    }

    @PostMapping("/{id}/evaluate-now")
    public ResponseEntity<ApiResponse<AlertEvaluationResultDto>> evaluateAlertNow(
            @PathVariable("id") String searchId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        AlertEvaluationResultDto result = savedSearchService.evaluateAlertNow(principal, searchId);
        return ResponseEntity.ok(ApiResponse.success("Search alert evaluated successfully", result));
    }
}
