package com.hyrrapp.modules.support.ticket.classification.controller;

import com.hyrrapp.modules.support.ticket.classification.dto.*;
import com.hyrrapp.modules.support.ticket.classification.service.TicketClassificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/classification")
@RequiredArgsConstructor
public class TicketClassificationController {

    private final TicketClassificationService classificationService;

    // --- Customer & Public Retrieval Endpoints ---

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ClassificationSummaryDto> getSummary() {
        return ResponseEntity.ok(classificationService.getSummary());
    }

    @GetMapping("/categories")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<CategoryDto>> getActiveCategories(
            @RequestParam(required = false) String scope) {
        return ResponseEntity.ok(classificationService.getCategories(true, scope));
    }

    @GetMapping("/categories/{categoryId}/subcategories")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<SubcategoryDto>> getSubcategories(
            @PathVariable Long categoryId) {
        return ResponseEntity.ok(classificationService.getSubcategoriesByCategory(categoryId, true));
    }

    @GetMapping("/tags")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<TagDto>> getActiveTags(
            @RequestParam(required = false) String scope) {
        return ResponseEntity.ok(classificationService.getTags(true, scope));
    }

    @GetMapping("/fields")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<CustomFieldDefinitionDto>> getApplicableFields(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long subcategoryId,
            @RequestParam(defaultValue = "CUSTOMER") String audience) {
        return ResponseEntity.ok(classificationService.getApplicableCustomFields(categoryId, subcategoryId, audience, true));
    }

    // --- Administrative Configuration Endpoints ---

    @GetMapping("/admin/categories")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<CategoryDto>> getAllCategoriesAdmin(
            @RequestParam(required = false) String scope) {
        return ResponseEntity.ok(classificationService.getCategories(false, scope));
    }

    @PostMapping("/admin/categories")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CategoryDto> createCategory(
            @Valid @RequestBody CreateCategoryRequest request) {
        CategoryDto created = classificationService.createCategory(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/admin/categories/{id}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CategoryDto> updateCategoryStatus(
            @PathVariable Long id,
            @RequestParam boolean active) {
        return ResponseEntity.ok(classificationService.updateCategoryStatus(id, active));
    }

    @PostMapping("/admin/subcategories")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SubcategoryDto> createSubcategory(
            @Valid @RequestBody CreateSubcategoryRequest request) {
        SubcategoryDto created = classificationService.createSubcategory(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/admin/subcategories/{id}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SubcategoryDto> updateSubcategoryStatus(
            @PathVariable Long id,
            @RequestParam boolean active) {
        return ResponseEntity.ok(classificationService.updateSubcategoryStatus(id, active));
    }

    @GetMapping("/admin/tags")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<TagDto>> getAllTagsAdmin(
            @RequestParam(required = false) String scope) {
        return ResponseEntity.ok(classificationService.getTags(false, scope));
    }

    @PostMapping("/admin/tags")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TagDto> createTag(
            @Valid @RequestBody CreateTagRequest request) {
        TagDto created = classificationService.createTag(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/admin/tags/{id}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TagDto> updateTagStatus(
            @PathVariable Long id,
            @RequestParam boolean active) {
        return ResponseEntity.ok(classificationService.updateTagStatus(id, active));
    }

    @GetMapping("/admin/fields")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<CustomFieldDefinitionDto>> getAllFieldsAdmin() {
        return ResponseEntity.ok(classificationService.getAllCustomFields());
    }

    @PostMapping("/admin/fields")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CustomFieldDefinitionDto> createCustomFieldDefinition(
            @Valid @RequestBody CreateCustomFieldDefinitionRequest request) {
        CustomFieldDefinitionDto created = classificationService.createCustomFieldDefinition(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/admin/fields/{id}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CustomFieldDefinitionDto> updateCustomFieldStatus(
            @PathVariable Long id,
            @RequestParam boolean active) {
        return ResponseEntity.ok(classificationService.updateCustomFieldStatus(id, active));
    }
}

