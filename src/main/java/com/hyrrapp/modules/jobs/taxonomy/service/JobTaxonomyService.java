package com.hyrrapp.modules.jobs.taxonomy.service;

import com.hyrrapp.modules.jobs.taxonomy.dto.*;

import java.util.List;

public interface JobTaxonomyService {

    // Categories
    List<JobCategoryDto> getCategoryHierarchy(boolean activeOnly);
    List<JobCategoryDto> getAllCategories(boolean activeOnly);
    JobCategoryDto getCategoryById(Long id);
    JobCategoryDto getCategoryBySlug(String slug);
    List<JobCategoryDto> searchCategories(String query, boolean activeOnly);
    JobCategoryDto createCategory(CategoryCreateUpdateRequest request, String actor);
    JobCategoryDto updateCategory(Long id, CategoryCreateUpdateRequest request, String actor);
    void setCategoryActive(Long id, boolean active, String actor);

    // Skills
    List<SkillTaxonomyDto> getPopularSkills(int limit);
    List<SkillSearchResultDto> searchSkills(String query, int limit);
    String resolveSkillAlias(String text);
    SkillTaxonomyDto getSkillById(Long id);
    SkillTaxonomyDto createSkill(SkillCreateUpdateRequest request, String actor);
    SkillTaxonomyDto updateSkill(Long id, SkillCreateUpdateRequest request, String actor);
    void setSkillActive(Long id, boolean active, String actor);

    // Locations
    List<LocationReferenceDto> getLocationHierarchy(boolean activeOnly);
    List<LocationReferenceDto> getCountries(boolean activeOnly);
    List<LocationReferenceDto> getStatesByCountry(String countryCode, boolean activeOnly);
    List<LocationReferenceDto> getCitiesByParent(Long parentId, boolean activeOnly);
    List<LocationReferenceDto> searchLocations(String query, int limit, boolean activeOnly);
    LocationReferenceDto getLocationById(Long id);
    LocationReferenceDto createLocation(LocationCreateUpdateRequest request, String actor);
    LocationReferenceDto updateLocation(Long id, LocationCreateUpdateRequest request, String actor);
    void setLocationActive(Long id, boolean active, String actor);

    // Classifications & Bundle
    List<ClassificationOptionDto> getEmploymentTypes();
    List<ClassificationOptionDto> getWorkplaceArrangements();
    List<ClassificationOptionDto> getExperienceLevels();
    List<ClassificationOptionDto> getEducationLevels();
    ReferenceDataBundleDto getReferenceDataBundle();
}
