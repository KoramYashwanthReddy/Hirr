package com.hyrrapp.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateRecommendationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private Long candidateId;
    private String fullName;
    private String headline;
    private String location;
    private String avatarUrl;
    private Double yearsOfExperience;
    private String experienceSummary;

    @Builder.Default
    private List<String> verifiedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();

    private Integer skillMatchScore;
    private Double compatibilityScore;
    private String compatibilityLevel;
    private Integer matchedSkillsCount;
    private Integer missingSkillsCount;

    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();

    private String experienceAlignment;
    private String qualificationSummary;
    private String preferenceFit;
    private Boolean hasApplied;
    private Boolean isSaved;
    private String matchExplanation;
    private String availabilityStatus;

    @Builder.Default
    private List<String> preferredWorkModes = new ArrayList<>();

    private Long targetRequisitionId;
    private String targetRequisitionTitle;
    private LocalDateTime recommendedAt;
    private String trackingId;
}
