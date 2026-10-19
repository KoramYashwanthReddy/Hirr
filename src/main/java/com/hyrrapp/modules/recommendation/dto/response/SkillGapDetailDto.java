package com.hyrrapp.modules.recommendation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.SkillGapStatus;
import com.hyrrapp.modules.recommendation.enums.SkillPriority;
import lombok.*;

import java.io.Serializable;

/**
 * Detailed representation of a single skill comparison against target job requirements.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillGapDetailDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long skillId;
    private String skillName;
    private String skillCategory;
    private String requirementType; // REQUIRED or PREFERRED
    private String userEvidence;    // VERIFIED, EVIDENCE_SUPPORTED, DECLARED, NONE
    private String userProficiency; // BEGINNER, INTERMEDIATE, ADVANCED, EXPERT, NONE
    private Double yearsOfExperience;
    private SkillGapStatus gapStatus;
    private SkillPriority priority;
    private Integer marketDemandScore;
    private Integer matchingJobsCount;
    private String actionableAdvice;
}
