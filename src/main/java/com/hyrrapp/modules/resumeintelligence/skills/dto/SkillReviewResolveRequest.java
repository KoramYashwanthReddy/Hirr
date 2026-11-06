package com.hyrrapp.modules.resumeintelligence.skills.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillReviewResolveRequest {

    /**
     * Either map as an alias to existing skill or create a new skill.
     * Mode: "MAP_ALIAS" or "CREATE_SKILL"
     */
    @NotNull
    private String resolutionMode;

    // Required if mode is "MAP_ALIAS"
    private Long targetSkillId;

    // Required if mode is "CREATE_SKILL"
    private String newSkillName;
    private String newSkillCategory;
    private Long newSkillCategoryId;
    private String description;
}

