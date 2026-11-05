package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchDto;
import com.hyrrapp.modules.search.template.dto.SearchTemplateDtos.*;
import com.hyrrapp.modules.search.template.service.SearchTemplateService;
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
@RequestMapping("/api/v1/search/templates")
@RequiredArgsConstructor
public class SearchTemplateController {

    private final SearchTemplateService templateService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SearchTemplateDto>>> listTemplates(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(dir, sortBy));

        Page<SearchTemplateDto> result = templateService.listTemplates(
                principal,
                category,
                domain,
                query,
                pageRequest
        );
        return ResponseEntity.ok(ApiResponse.success("Search templates retrieved successfully", result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SearchTemplateDto>> createTemplate(
            @Valid @RequestBody CreateSearchTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SearchTemplateDto result = templateService.createTemplate(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Search template created successfully", result));
    }

    @GetMapping("/{templateId}")
    public ResponseEntity<ApiResponse<SearchTemplateDto>> getTemplate(
            @PathVariable("templateId") String templateId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SearchTemplateDto result = templateService.getTemplate(principal, templateId);
        return ResponseEntity.ok(ApiResponse.success("Search template details retrieved", result));
    }

    @PutMapping("/{templateId}")
    public ResponseEntity<ApiResponse<SearchTemplateDto>> updateTemplate(
            @PathVariable("templateId") String templateId,
            @Valid @RequestBody UpdateSearchTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SearchTemplateDto result = templateService.updateTemplate(principal, templateId, request);
        return ResponseEntity.ok(ApiResponse.success("Search template updated successfully", result));
    }

    @PostMapping("/{templateId}/duplicate")
    public ResponseEntity<ApiResponse<SearchTemplateDto>> duplicateTemplate(
            @PathVariable("templateId") String templateId,
            @RequestParam(required = false) String name,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SearchTemplateDto result = templateService.duplicateTemplate(principal, templateId, name);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Search template duplicated successfully", result));
    }

    @DeleteMapping("/{templateId}")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(
            @PathVariable("templateId") String templateId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        templateService.deleteTemplate(principal, templateId);
        return ResponseEntity.ok(ApiResponse.success("Search template deleted successfully", null));
    }

    @PostMapping("/{templateId}/execute")
    public ResponseEntity<ApiResponse<TemplateExecutionResultDto>> executeTemplate(
            @PathVariable("templateId") String templateId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        TemplateExecutionResultDto result = templateService.executeTemplate(
                principal,
                templateId,
                PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Search template executed successfully", result));
    }

    @PostMapping("/{templateId}/to-saved-search")
    public ResponseEntity<ApiResponse<SavedSearchDto>> createSavedSearchFromTemplate(
            @PathVariable("templateId") String templateId,
            @RequestBody(required = false) CreateSavedSearchFromTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SavedSearchDto result = templateService.createSavedSearchFromTemplate(principal, templateId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Saved search created from template successfully", result));
    }

    @GetMapping("/{templateId}/validate")
    public ResponseEntity<ApiResponse<TemplateValidationResultDto>> validateTemplate(
            @PathVariable("templateId") String templateId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        TemplateValidationResultDto result = templateService.validateTemplate(principal, templateId);
        return ResponseEntity.ok(ApiResponse.success("Template validation completed", result));
    }
}

