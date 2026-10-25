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
public class JobRecommendationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private Long jobId;
    private String title;
    private Long companyId;
    private String companyName;
    private String companyDomain;
    private String companyLogoUrl;
    private String location;
    private String workMode;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String salaryRange;

    private Integer matchScore;
    private String compatibilityLevel;
    private String explanation;

    @Builder.Default
    private List<String> matchHighlights = new ArrayList<>();

    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();

    private Boolean isSaved;
    private Boolean hasApplied;
    private Integer openingsCount;
    private String applicationDeadline;
    private LocalDateTime recommendedAt;
    private String trackingId;
}
