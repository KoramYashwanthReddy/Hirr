package com.hyrrapp.search.template.controller;

import com.hyrrapp.search.saved.dto.SavedSearchDtos.SavedSearchDto;
import com.hyrrapp.search.template.dto.SearchTemplateDtos.*;
import com.hyrrapp.search.template.service.SearchTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/templates")
@RequiredArgsConstructor
@Tag(name = "Search Templates", description = "Reusable search template management and execution (Module 73)")
public class SearchTemplateController {

    private final SearchTemplateService templateService;

    @GetMapping
    @Operation(summary = "List search templates for authenticated user")
    public ResponseEntity<Page<SearchTemplateDto>> listTemplates(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(dir, sortBy));

        Page<SearchTemplateDto> result = templateService.listTemplates(
                userId,
                category,
                domain,
                query,
                pageRequest
        );
        return ResponseEntity.ok(result);
    }

    @PostMapping
    @Operation(summary = "Create a reusable search template")
    public ResponseEntity<SearchTemplateDto> createTemplate(
            @Valid @RequestBody CreateSearchTemplateRequest request,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @RequestHeader(value = "X-Tenant-Id", defaultValue = "0") Long tenantId
    ) {
        SearchTemplateDto result = templateService.createTemplate(userId, tenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/{templateId}")
    @Operation(summary = "Get single search template details")
    public ResponseEntity<SearchTemplateDto> getTemplate(
            @PathVariable("templateId") String templateId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        SearchTemplateDto result = templateService.getTemplate(userId, templateId);
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{templateId}")
    @Operation(summary = "Update an existing search template")
    public ResponseEntity<SearchTemplateDto> updateTemplate(
            @PathVariable("templateId") String templateId,
            @Valid @RequestBody UpdateSearchTemplateRequest request,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        SearchTemplateDto result = templateService.updateTemplate(userId, templateId, request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{templateId}/duplicate")
    @Operation(summary = "Duplicate a search template")
    public ResponseEntity<SearchTemplateDto> duplicateTemplate(
            @PathVariable("templateId") String templateId,
            @RequestParam(required = false) String name,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        SearchTemplateDto result = templateService.duplicateTemplate(userId, templateId, name);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @DeleteMapping("/{templateId}")
    @Operation(summary = "Delete a search template")
    public ResponseEntity<Void> deleteTemplate(
            @PathVariable("templateId") String templateId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        templateService.deleteTemplate(userId, templateId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{templateId}/execute")
    @Operation(summary = "Execute search template")
    public ResponseEntity<TemplateExecutionResultDto> executeTemplate(
            @PathVariable("templateId") String templateId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        TemplateExecutionResultDto result = templateService.executeTemplate(
                userId,
                templateId,
                PageRequest.of(page, size)
        );
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{templateId}/to-saved-search")
    @Operation(summary = "Create a Module 72 saved search from template")
    public ResponseEntity<SavedSearchDto> createSavedSearchFromTemplate(
            @PathVariable("templateId") String templateId,
            @RequestBody(required = false) CreateSavedSearchFromTemplateRequest request,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        SavedSearchDto result = templateService.createSavedSearchFromTemplate(userId, templateId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/{templateId}/validate")
    @Operation(summary = "Validate search template criteria")
    public ResponseEntity<TemplateValidationResultDto> validateTemplate(
            @PathVariable("templateId") String templateId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        TemplateValidationResultDto result = templateService.validateTemplate(userId, templateId);
        return ResponseEntity.ok(result);
    }
}

