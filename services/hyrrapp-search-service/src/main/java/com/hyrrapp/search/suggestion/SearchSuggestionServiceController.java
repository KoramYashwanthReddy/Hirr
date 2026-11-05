package com.hyrrapp.search.suggestion;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.suggestion.SearchSuggestionDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for HUSP Module 76 in Search Microservice.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/suggestions")
@RequiredArgsConstructor
public class SearchSuggestionServiceController {

    private final SearchSuggestionService suggestionService;

    @GetMapping("/query")
    public ResponseEntity<ApiResponse<SearchSuggestionResponse>> getSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false, defaultValue = "JOB") String domain,
            @RequestParam(required = false, defaultValue = "10") int limit,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        Long userId = principal != null ? principal.getId() : null;
        Long tenantId = principal != null ? principal.getCompanyId() : null;
        SearchSuggestionResponse response = suggestionService.getSuggestions(query, category, domain, limit, userId, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Suggestions retrieved successfully", response));
    }

    @GetMapping("/skills")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getSkillSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "10") int limit
    ) {
        List<SearchSuggestionItemDto> skills = suggestionService.getSkillSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.success("Skill suggestions retrieved successfully", skills));
    }

    @GetMapping("/titles")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getJobTitleSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "10") int limit
    ) {
        List<SearchSuggestionItemDto> titles = suggestionService.getJobTitleSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.success("Job title suggestions retrieved successfully", titles));
    }

    @GetMapping("/locations")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getLocationSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "10") int limit
    ) {
        List<SearchSuggestionItemDto> locations = suggestionService.getLocationSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.success("Location suggestions retrieved successfully", locations));
    }

    @GetMapping("/filters")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getFilterSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "JOB") String domain,
            @RequestParam(required = false, defaultValue = "5") int limit
    ) {
        List<SearchSuggestionItemDto> filters = suggestionService.getFilterSuggestions(query, domain, limit);
        return ResponseEntity.ok(ApiResponse.success("Filter suggestions retrieved successfully", filters));
    }

    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getRecentQuerySuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "5") int limit,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        Long userId = principal != null ? principal.getId() : null;
        List<SearchSuggestionItemDto> recent = suggestionService.getRecentQuerySuggestions(query, limit, userId);
        return ResponseEntity.ok(ApiResponse.success("Recent queries retrieved successfully", recent));
    }

    @PostMapping("/boolean-assistance")
    public ResponseEntity<ApiResponse<BooleanAssistanceResponse>> getBooleanAssistance(
            @RequestBody BooleanAssistanceRequest request
    ) {
        BooleanAssistanceResponse assistance = suggestionService.getBooleanAssistance(request);
        return ResponseEntity.ok(ApiResponse.success("Boolean assistance evaluated successfully", assistance));
    }

    @PostMapping("/nlp-assistance")
    public ResponseEntity<ApiResponse<NlpAssistanceResponse>> getNlpAssistance(
            @RequestBody NlpAssistanceRequest request
    ) {
        NlpAssistanceResponse assistance = suggestionService.getNlpAssistance(request);
        return ResponseEntity.ok(ApiResponse.success("NLP assistance evaluated successfully", assistance));
    }

    @PostMapping("/contextual")
    public ResponseEntity<ApiResponse<ContextualSuggestionResponse>> getContextualSuggestions(
            @RequestBody ContextualSuggestionRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        Long userId = principal != null ? principal.getId() : null;
        ContextualSuggestionResponse response = suggestionService.getContextualSuggestions(request, userId);
        return ResponseEntity.ok(ApiResponse.success("Contextual suggestions evaluated successfully", response));
    }
}

