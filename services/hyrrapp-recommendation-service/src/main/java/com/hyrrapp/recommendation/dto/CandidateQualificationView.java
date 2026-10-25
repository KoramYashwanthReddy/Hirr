package com.hyrrapp.recommendation.dto;

import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateQualificationView implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long candidateId;
    private String fullName;
    private String headline;
    private String location;
    private String avatarUrl;
    private Double yearsOfExperience;
    private String experienceSummary;
    private Boolean publicVisibility;

    @Builder.Default
    private List<String> allSkills = new ArrayList<>();

    @Builder.Default
    private List<String> verifiedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> proficientSkills = new ArrayList<>();

    @Builder.Default
    private List<String> degrees = new ArrayList<>();

    @Builder.Default
    private List<String> preferredWorkModes = new ArrayList<>();

    @Builder.Default
    private List<String> preferredEmploymentTypes = new ArrayList<>();
}
