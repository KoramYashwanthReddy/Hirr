package com.hyrrapp.modules.recommendation.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.recommendation.enums.ProficiencyLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

/**
 * Request payload for associating a canonical skill with a user's professional profile.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSkillCreateRequest {

    private Long skillId;

    private String skillName;

    @Builder.Default
    private ProficiencyLevel proficiencyLevel = ProficiencyLevel.INTERMEDIATE;

    @Min(value = 0, message = "Years of experience cannot be negative")
    @Max(value = 70, message = "Years of experience cannot exceed 70")
    @Builder.Default
    private Double yearsOfExperience = 1.0;

    @JsonProperty("isPrimary")
    @JsonAlias({"primary", "isPrimary"})
    @Builder.Default
    private boolean isPrimary = true;
}
