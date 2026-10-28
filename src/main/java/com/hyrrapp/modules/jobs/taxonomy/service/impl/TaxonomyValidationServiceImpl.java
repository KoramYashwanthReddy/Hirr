package com.hyrrapp.modules.jobs.taxonomy.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity;
import com.hyrrapp.modules.jobs.taxonomy.entity.LocationReference;
import com.hyrrapp.modules.jobs.taxonomy.enums.EducationLevelClassification;
import com.hyrrapp.modules.jobs.taxonomy.enums.EmploymentTypeClassification;
import com.hyrrapp.modules.jobs.taxonomy.enums.ExperienceLevelClassification;
import com.hyrrapp.modules.jobs.taxonomy.enums.WorkplaceArrangementClassification;
import com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.LocationReferenceRepository;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.jobs.taxonomy.service.TaxonomyValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaxonomyValidationServiceImpl implements TaxonomyValidationService {

    private final JobCategoryRepository categoryRepository;
    private final LocationReferenceRepository locationReferenceRepository;
    private final JobTaxonomyService jobTaxonomyService;

    @Override
    public JobCategoryEntity validateAndResolveCategory(Long categoryId) {
        return validateCategoryId(categoryId, true);
    }

    @Override
    public JobCategoryEntity validateCategoryId(Long categoryId, boolean checkActive) {
        if (categoryId == null) {
            return null;
        }
        JobCategoryEntity category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found with id: " + categoryId));

        if (checkActive && !Boolean.TRUE.equals(category.getIsActive())) {
            throw new BadRequestException("Selected job category '" + category.getName() + "' is inactive and cannot be assigned to new jobs");
        }
        return category;
    }

    @Override
    public LocationReference validateLocationId(Long locationId) {
        if (locationId == null) {
            return null;
        }
        LocationReference loc = locationReferenceRepository.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location reference not found with id: " + locationId));
        if (!Boolean.TRUE.equals(loc.getIsActive())) {
            throw new BadRequestException("Selected location '" + loc.getName() + "' is inactive");
        }
        return loc;
    }

    @Override
    public LocationReference validateAndResolveLocation(Long locationId, String locationText) {
        if (locationId != null) {
            return validateLocationId(locationId);
        }
        if (locationText != null && !locationText.trim().isBlank()) {
            String norm = locationText.trim().toLowerCase().replaceAll("\\s+", " ");
            List<LocationReference> matches = locationReferenceRepository.searchActiveLocations(norm);
            if (!matches.isEmpty()) {
                return matches.get(0);
            }
        }
        return null;
    }

    @Override
    public List<String> normalizeAndCanonicalizeSkills(List<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> uniqueCanonicalSkills = new LinkedHashSet<>();
        for (String raw : rawSkills) {
            if (raw == null || raw.trim().isBlank()) {
                continue;
            }
            String canonicalName = jobTaxonomyService.resolveSkillAlias(raw.trim());
            if (canonicalName != null && !canonicalName.isBlank()) {
                uniqueCanonicalSkills.add(canonicalName.trim());
            }
        }

        return new ArrayList<>(uniqueCanonicalSkills);
    }

    @Override
    public String normalizeAndCanonicalizeSkills(String rawSkills) {
        if (rawSkills == null || rawSkills.trim().isBlank()) {
            return rawSkills;
        }
        List<String> split = Arrays.stream(rawSkills.split("[,;|/]"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
        List<String> canonical = normalizeAndCanonicalizeSkills(split);
        return String.join(", ", canonical);
    }

    @Override
    public EmploymentTypeClassification validateEmploymentType(String type) {
        if (type == null || type.trim().isBlank()) {
            return EmploymentTypeClassification.FULL_TIME;
        }
        EmploymentTypeClassification classification = EmploymentTypeClassification.fromString(type);
        if (classification == null) {
            throw new BadRequestException("Invalid employment type: " + type + ". Allowed types: Full-time, Part-time, Contract, Internship, Temporary, Freelance");
        }
        return classification;
    }

    @Override
    public WorkplaceArrangementClassification validateWorkMode(String mode) {
        if (mode == null || mode.trim().isBlank()) {
            return WorkplaceArrangementClassification.ON_SITE;
        }
        WorkplaceArrangementClassification classification = WorkplaceArrangementClassification.fromString(mode);
        if (classification == null) {
            throw new BadRequestException("Invalid work mode: " + mode + ". Allowed modes: On-site, Hybrid, Remote");
        }
        return classification;
    }

    @Override
    public WorkplaceArrangementClassification validateWorkplaceArrangement(String mode) {
        return validateWorkMode(mode);
    }

    @Override
    public ExperienceLevelClassification validateExperienceLevel(String level) {
        if (level == null || level.trim().isBlank()) {
            return ExperienceLevelClassification.MID_LEVEL;
        }
        ExperienceLevelClassification classification = ExperienceLevelClassification.fromString(level);
        if (classification == null) {
            throw new BadRequestException("Invalid experience level: " + level + ". Allowed: Entry-level, Mid-level, Senior, Lead / Staff, Executive / Director");
        }
        return classification;
    }

    @Override
    public EducationLevelClassification validateEducationRequirement(String education) {
        if (education == null || education.trim().isBlank()) {
            return EducationLevelClassification.NOT_SPECIFIED;
        }
        EducationLevelClassification classification = EducationLevelClassification.fromString(education);
        return classification != null ? classification : EducationLevelClassification.NOT_SPECIFIED;
    }
}
