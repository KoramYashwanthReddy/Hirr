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
public class JobPostingCandidateView implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String title;
    private Long companyId;
    private String company;
    private String companyDomain;
    private String location;
    private String department;
    private String employmentType;
    private String experienceLevel;
    private String salaryRange;
    private String status; // ACTIVE, CLOSED, DRAFT
    private String skills; // Raw comma-separated or list

    @Builder.Default
    private List<String> parsedRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> parsedPreferredSkills = new ArrayList<>();

    public List<String> getRequiredSkills() {
        return parsedRequiredSkills != null ? parsedRequiredSkills : new ArrayList<>();
    }

    public List<String> getPreferredSkills() {
        return parsedPreferredSkills != null ? parsedPreferredSkills : new ArrayList<>();
    }
}
