package com.hyrrapp.modules.recommendation.dto;

import com.hyrrapp.modules.recommendation.enums.ProficiencyLevel;
import com.hyrrapp.modules.recommendation.enums.SkillVerificationStatus;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Standard DTO representing a user's professional skill, proficiency, and verification status.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSkillDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long skillId;
    private String skillName;
    private String category;
    private boolean isPrimary;
    private ProficiencyLevel proficiencyLevel;
    private Double yearsOfExperience;
    private SkillVerificationStatus verificationStatus;
    private LocalDateTime createdAt;
}
