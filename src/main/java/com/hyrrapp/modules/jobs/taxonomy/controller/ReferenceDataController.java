package com.hyrrapp.modules.jobs.taxonomy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.taxonomy.dto.*;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reference-data")
@RequiredArgsConstructor
public class ReferenceDataController {

    private final JobTaxonomyService taxonomyService;

    @GetMapping("/bundle")
    public ResponseEntity<ApiResponse<ReferenceDataBundleDto>> getReferenceBundle() {
        ReferenceDataBundleDto bundle = taxonomyService.getReferenceDataBundle();
        return ResponseEntity.ok(ApiResponse.success("Reference data bundle retrieved successfully", bundle));
    }

    @GetMapping("/all")
    public ResponseEntity<ApiResponse<ReferenceDataBundleDto>> getAllReferenceData() {
        return getReferenceBundle();
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<JobCategoryDto>>> getCategories(
            @RequestParam(value = "hierarchy", defaultValue = "true") boolean hierarchy,
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<JobCategoryDto> categories = hierarchy
                ? taxonomyService.getCategoryHierarchy(activeOnly)
                : taxonomyService.getAllCategories(activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Job categories retrieved successfully", categories));
    }

    @GetMapping("/categories/search")
    public ResponseEntity<ApiResponse<List<JobCategoryDto>>> searchCategories(
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<JobCategoryDto> results = taxonomyService.searchCategories(query, activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Categories search completed", results));
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<JobCategoryDto>> getCategoryById(@PathVariable("id") Long id) {
        JobCategoryDto category = taxonomyService.getCategoryById(id);
        return ResponseEntity.ok(ApiResponse.success("Job category retrieved successfully", category));
    }

    @GetMapping("/skills/popular")
    public ResponseEntity<ApiResponse<List<SkillTaxonomyDto>>> getPopularSkills(
            @RequestParam(value = "limit", defaultValue = "30") int limit) {
        List<SkillTaxonomyDto> skills = taxonomyService.getPopularSkills(limit);
        return ResponseEntity.ok(ApiResponse.success("Popular skills retrieved successfully", skills));
    }

    @GetMapping("/skills/search")
    public ResponseEntity<ApiResponse<List<SkillSearchResultDto>>> searchSkills(
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "limit", defaultValue = "20") int limit) {
        List<SkillSearchResultDto> skills = taxonomyService.searchSkills(query, limit);
        return ResponseEntity.ok(ApiResponse.success("Skills search completed", skills));
    }

    @GetMapping("/skills/resolve")
    public ResponseEntity<ApiResponse<String>> resolveSkillAlias(
            @RequestParam("alias") String alias) {
        String canonical = taxonomyService.resolveSkillAlias(alias);
        return ResponseEntity.ok(ApiResponse.success("Skill resolved successfully", canonical));
    }

    @GetMapping("/locations/hierarchy")
    public ResponseEntity<ApiResponse<List<LocationReferenceDto>>> getLocationHierarchy(
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<LocationReferenceDto> hierarchy = taxonomyService.getLocationHierarchy(activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Location hierarchy retrieved successfully", hierarchy));
    }

    @GetMapping("/locations/countries")
    public ResponseEntity<ApiResponse<List<LocationReferenceDto>>> getCountries(
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<LocationReferenceDto> countries = taxonomyService.getCountries(activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Countries retrieved successfully", countries));
    }

    @GetMapping("/locations/states")
    public ResponseEntity<ApiResponse<List<LocationReferenceDto>>> getStates(
            @RequestParam("countryCode") String countryCode,
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<LocationReferenceDto> states = taxonomyService.getStatesByCountry(countryCode, activeOnly);
        return ResponseEntity.ok(ApiResponse.success("States retrieved successfully", states));
    }

    @GetMapping("/locations/cities")
    public ResponseEntity<ApiResponse<List<LocationReferenceDto>>> getCities(
            @RequestParam("parentId") Long parentId,
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<LocationReferenceDto> cities = taxonomyService.getCitiesByParent(parentId, activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Cities retrieved successfully", cities));
    }

    @GetMapping("/locations/search")
    public ResponseEntity<ApiResponse<List<LocationReferenceDto>>> searchLocations(
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "limit", defaultValue = "20") int limit,
            @RequestParam(value = "activeOnly", defaultValue = "true") boolean activeOnly) {
        List<LocationReferenceDto> locations = taxonomyService.searchLocations(query, limit, activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Location search completed", locations));
    }

    @GetMapping("/employment-types")
    public ResponseEntity<ApiResponse<List<ClassificationOptionDto>>> getEmploymentTypes() {
        return ResponseEntity.ok(ApiResponse.success("Employment types retrieved", taxonomyService.getEmploymentTypes()));
    }

    @GetMapping("/workplace-arrangements")
    public ResponseEntity<ApiResponse<List<ClassificationOptionDto>>> getWorkplaceArrangements() {
        return ResponseEntity.ok(ApiResponse.success("Workplace arrangements retrieved", taxonomyService.getWorkplaceArrangements()));
    }

    @GetMapping("/experience-levels")
    public ResponseEntity<ApiResponse<List<ClassificationOptionDto>>> getExperienceLevels() {
        return ResponseEntity.ok(ApiResponse.success("Experience levels retrieved", taxonomyService.getExperienceLevels()));
    }

    @GetMapping("/education-levels")
    public ResponseEntity<ApiResponse<List<ClassificationOptionDto>>> getEducationLevels() {
        return ResponseEntity.ok(ApiResponse.success("Education levels retrieved", taxonomyService.getEducationLevels()));
    }
}
