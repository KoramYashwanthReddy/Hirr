package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.enums.SkillMatchStatus;
import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Detailed skill-to-job matching analysis detailing matching, missing, and additional skills.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillMatchResultDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String jobTitle;
    private String companyName;
    private int totalJobSkills;
    private int matchedSkillsCount;
    private int missingSkillsCount;
    private double skillCoveragePercentage;
    private SkillMatchStatus matchStatus;

    @Builder.Default
    private List<UserSkillDto> matchedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();

    @Builder.Default
    private List<String> additionalUserSkills = new ArrayList<>();

    private String experienceAlignment;
    private String explanation;
}
