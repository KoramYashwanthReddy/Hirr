package com.hyrrapp.modules.jobs.taxonomy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferenceDataBundleDto {
    @Builder.Default
    private List<JobCategoryDto> categories = new ArrayList<>();

    @Builder.Default
    private List<ClassificationOptionDto> employmentTypes = new ArrayList<>();

    @Builder.Default
    private List<ClassificationOptionDto> workplaceArrangements = new ArrayList<>();

    @Builder.Default
    private List<ClassificationOptionDto> experienceLevels = new ArrayList<>();

    @Builder.Default
    private List<ClassificationOptionDto> educationLevels = new ArrayList<>();

    @Builder.Default
    private List<SkillTaxonomyDto> popularSkills = new ArrayList<>();

    @Builder.Default
    private List<LocationReferenceDto> popularLocations = new ArrayList<>();
}
