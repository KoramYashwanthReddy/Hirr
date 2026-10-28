package com.hyrrapp.modules.jobs.taxonomy.service;

import com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity;
import com.hyrrapp.modules.jobs.taxonomy.entity.LocationReference;
import com.hyrrapp.modules.jobs.taxonomy.enums.EducationLevelClassification;
import com.hyrrapp.modules.jobs.taxonomy.enums.EmploymentTypeClassification;
import com.hyrrapp.modules.jobs.taxonomy.enums.ExperienceLevelClassification;
import com.hyrrapp.modules.jobs.taxonomy.enums.WorkplaceArrangementClassification;

import java.util.List;

public interface TaxonomyValidationService {

    JobCategoryEntity validateAndResolveCategory(Long categoryId);

    JobCategoryEntity validateCategoryId(Long categoryId, boolean checkActive);

    LocationReference validateLocationId(Long locationId);

    LocationReference validateAndResolveLocation(Long locationId, String locationText);

    List<String> normalizeAndCanonicalizeSkills(List<String> rawSkills);

    String normalizeAndCanonicalizeSkills(String rawSkills);

    EmploymentTypeClassification validateEmploymentType(String type);

    WorkplaceArrangementClassification validateWorkMode(String mode);

    WorkplaceArrangementClassification validateWorkplaceArrangement(String mode);

    ExperienceLevelClassification validateExperienceLevel(String level);

    EducationLevelClassification validateEducationRequirement(String education);
}
