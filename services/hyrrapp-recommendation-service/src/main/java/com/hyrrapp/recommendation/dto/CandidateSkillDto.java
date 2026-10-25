package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import com.hyrrapp.recommendation.enums.SkillVerificationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateSkillDto {

    private Long id;
    private Long candidateId;
    private String skillName;
    private String normalizedName;
    private SkillCategory category;
    private SkillProficiencyLevel proficiencyLevel;
    private Double yearsOfExperience;
    private boolean primary;
    private SkillVerificationStatus verificationStatus;
    private String evidenceSource;
    private Integer lastUsedYear;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
