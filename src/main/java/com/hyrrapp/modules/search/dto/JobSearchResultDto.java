package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Clean, safe DTO representing a discovered job posting in search results.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchResultDto {

    private Long id;
    private Long companyId;
    private String title;
    private String subtitle;
    private String company;
    private String companyDomain;
    private String location;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String workplaceType;
    private String salary;
    private Integer salaryMin;
    private Integer salaryMax;
    private String description;
    
    @Builder.Default
    private List<String> responsibilities = new ArrayList<>();
    
    private String skills;
    
    @Builder.Default
    private List<String> skillsList = new ArrayList<>();
    
    private Integer applicantsCount;
    private Integer openingsCount;
    private Boolean requireResume;
    private String status;
    private LocalDateTime createdAt;
    private String postedTime;
    private String logoText;
    private String companyClass;
    
    private Integer relevanceScore;
    private Boolean isSaved;
    private Boolean hasApplied;
    private Boolean easyApply;
    private Boolean earlyApplicant;
    
    @Builder.Default
    private List<JobBadgeDto> badges = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobBadgeDto {
        private String type;
        private String text;
    }
}
