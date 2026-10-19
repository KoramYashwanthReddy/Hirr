package com.hyrrapp.modules.recommendation.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.recommendation.enums.ProficiencyLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

/**
 * Request payload for modifying proficiency, experience, or primary flag for an existing user skill.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSkillUpdateRequest {

    private ProficiencyLevel proficiencyLevel;

    @Min(value = 0, message = "Years of experience cannot be negative")
    @Max(value = 70, message = "Years of experience cannot exceed 70")
    private Double yearsOfExperience;

    @JsonProperty("isPrimary")
    @JsonAlias({"primary", "isPrimary"})
    private Boolean isPrimary;
}
