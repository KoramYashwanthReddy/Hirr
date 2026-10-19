package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Unified career intelligence summary combining canonical profile, experience, skills,
 * education, credentials, and preference vectors for recommendation engines.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerIntelligenceSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String headline;
    private String currentPosition;
    private String industry;
    private Double totalExperienceYears;
    private CareerLevel careerLevel;
    private int skillsCount;

    @Builder.Default
    private List<UserSkillDto> primarySkills = new ArrayList<>();

    @Builder.Default
    private List<UserSkillDto> allSkills = new ArrayList<>();

    private String highestEducation;
    private int certificationsCount;

    @Builder.Default
    private List<String> activeGoals = new ArrayList<>();

    @Builder.Default
    private Set<String> preferredLocations = new HashSet<>();

    @Builder.Default
    private Set<String> preferredWorkModes = new HashSet<>();

    @Builder.Default
    private Set<String> desiredJobTitles = new HashSet<>();

    private BehavioralIntent primaryBehavioralIntent;
    private LocalDateTime calculatedAt;
}
