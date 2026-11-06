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

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.skills.service.TaxonomyAdministrationService taxonomyAdminService;

    public void setTaxonomyAdminService(com.hyrrapp.modules.resumeintelligence.skills.service.TaxonomyAdministrationService taxonomyAdminService) {
        this.taxonomyAdminService = taxonomyAdminService;
    }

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

    @GetMapping("/skills")
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.SkillTaxonomyAdminDto>>> getSkillsAdmin(
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        var results = taxonomyAdminService.getSkillsAdmin(query, categoryId, activeOnly, page, size);
        return ResponseEntity.ok(ApiResponse.success("Taxonomy skills retrieved successfully", results));
    }

    @GetMapping("/skills/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.SkillTaxonomyAdminDto>> getSkillDetail(
            @PathVariable("id") Long id) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        var skill = taxonomyAdminService.getSkillById(id);
        return ResponseEntity.ok(ApiResponse.success("Skill details retrieved successfully", skill));
    }

    @PatchMapping("/skills/{id}/deprecate")
    public ResponseEntity<ApiResponse<Void>> deprecateSkill(
            @PathVariable("id") Long id,
            @RequestParam("deprecated") boolean deprecated,
            @RequestParam(value = "replacementSkillId", required = false) Long replacementSkillId,
            Principal principal) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        String actor = principal != null ? principal.getName() : "superadmin";
        taxonomyAdminService.deprecateSkill(id, deprecated, replacementSkillId, actor);
        return ResponseEntity.ok(ApiResponse.success("Skill deprecation status updated successfully", null));
    }

    @PostMapping("/skills/{id}/aliases")
    public ResponseEntity<ApiResponse<Void>> addSkillAlias(
            @PathVariable("id") Long id,
            @RequestParam("alias") String alias,
            Principal principal) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        String actor = principal != null ? principal.getName() : "superadmin";
        taxonomyAdminService.addAlias(id, alias, actor);
        return ResponseEntity.ok(ApiResponse.success("Skill alias added successfully", null));
    }

    @DeleteMapping("/skills/{id}/aliases/{aliasId}")
    public ResponseEntity<ApiResponse<Void>> removeSkillAlias(
            @PathVariable("id") Long id,
            @PathVariable("aliasId") Long aliasId,
            Principal principal) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        String actor = principal != null ? principal.getName() : "superadmin";
        taxonomyAdminService.removeAlias(id, aliasId, actor);
        return ResponseEntity.ok(ApiResponse.success("Skill alias removed successfully", null));
    }

    @GetMapping("/review-items")
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewItemDto>>> getReviewItems(
            @RequestParam(value = "status", required = false) com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus status,
            @RequestParam(value = "type", required = false) com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType type,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        var results = taxonomyAdminService.getReviewItems(status, type, page, size);
        return ResponseEntity.ok(ApiResponse.success("Taxonomy review items retrieved successfully", results));
    }

    @PostMapping("/review-items/{id}/resolve")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewItemDto>> resolveReviewItem(
            @PathVariable("id") Long id,
            @Valid @RequestBody com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewResolveRequest request,
            Principal principal) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        String actor = principal != null ? principal.getName() : "superadmin";
        var resolved = taxonomyAdminService.resolveReviewItem(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Review item resolved successfully", resolved));
    }

    @PostMapping("/review-items/{id}/reject")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewItemDto>> rejectReviewItem(
            @PathVariable("id") Long id,
            @RequestBody(required = false) com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewRejectRequest request,
            Principal principal) {
        if (taxonomyAdminService == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Taxonomy admin service is not configured");
        }
        String actor = principal != null ? principal.getName() : "superadmin";
        var rejected = taxonomyAdminService.rejectReviewItem(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Review item rejected successfully", rejected));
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
