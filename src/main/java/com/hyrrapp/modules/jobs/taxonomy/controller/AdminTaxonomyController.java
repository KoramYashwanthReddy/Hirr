package com.hyrrapp.modules.jobs.taxonomy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.taxonomy.dto.*;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/super-admin/taxonomy")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class AdminTaxonomyController {

    private final JobTaxonomyService taxonomyService;

    // Categories Management
    @PostMapping("/categories")
    public ResponseEntity<ApiResponse<JobCategoryDto>> createCategory(
            @Valid @RequestBody CategoryCreateUpdateRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        JobCategoryDto created = taxonomyService.createCategory(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Category created successfully", created));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<JobCategoryDto>> updateCategory(
            @PathVariable("id") Long id,
            @Valid @RequestBody CategoryCreateUpdateRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        JobCategoryDto updated = taxonomyService.updateCategory(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Category updated successfully", updated));
    }

    @PatchMapping("/categories/{id}/status")
    public ResponseEntity<ApiResponse<Void>> setCategoryStatus(
            @PathVariable("id") Long id,
            @RequestParam("active") boolean active,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        taxonomyService.setCategoryActive(id, active, actor);
        return ResponseEntity.ok(ApiResponse.success("Category status updated to " + (active ? "ACTIVE" : "INACTIVE"), null));
    }

    // Skills Management
    @PostMapping("/skills")
    public ResponseEntity<ApiResponse<SkillTaxonomyDto>> createSkill(
            @Valid @RequestBody SkillCreateUpdateRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        SkillTaxonomyDto created = taxonomyService.createSkill(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Skill created successfully", created));
    }

    @PutMapping("/skills/{id}")
    public ResponseEntity<ApiResponse<SkillTaxonomyDto>> updateSkill(
            @PathVariable("id") Long id,
            @Valid @RequestBody SkillCreateUpdateRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        SkillTaxonomyDto updated = taxonomyService.updateSkill(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Skill updated successfully", updated));
    }

    @PatchMapping("/skills/{id}/status")
    public ResponseEntity<ApiResponse<Void>> setSkillStatus(
            @PathVariable("id") Long id,
            @RequestParam("active") boolean active,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        taxonomyService.setSkillActive(id, active, actor);
        return ResponseEntity.ok(ApiResponse.success("Skill status updated to " + (active ? "ACTIVE" : "INACTIVE"), null));
    }

    // Locations Management
    @PostMapping("/locations")
    public ResponseEntity<ApiResponse<LocationReferenceDto>> createLocation(
            @Valid @RequestBody LocationCreateUpdateRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        LocationReferenceDto created = taxonomyService.createLocation(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Location reference created successfully", created));
    }

    @PutMapping("/locations/{id}")
    public ResponseEntity<ApiResponse<LocationReferenceDto>> updateLocation(
            @PathVariable("id") Long id,
            @Valid @RequestBody LocationCreateUpdateRequest request,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        LocationReferenceDto updated = taxonomyService.updateLocation(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Location reference updated successfully", updated));
    }

    @PatchMapping("/locations/{id}/status")
    public ResponseEntity<ApiResponse<Void>> setLocationStatus(
            @PathVariable("id") Long id,
            @RequestParam("active") boolean active,
            Principal principal) {
        String actor = principal != null ? principal.getName() : "superadmin";
        taxonomyService.setLocationActive(id, active, actor);
        return ResponseEntity.ok(ApiResponse.success("Location status updated to " + (active ? "ACTIVE" : "INACTIVE"), null));
    }
}
