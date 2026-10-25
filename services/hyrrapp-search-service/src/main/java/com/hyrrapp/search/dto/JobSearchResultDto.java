package com.hyrrapp.search.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchResultDto {
    private Long id;
    private String title;
    private String companyName;
    private Long companyId;
    private String location;
    private String workMode;
    private String employmentType;
    private String experienceLevel;
    private String department;
    private List<String> skills;
    private Integer salaryMin;
    private Integer salaryMax;
    private String currency;
    private String description;
    private String status;
    private LocalDateTime postedAt;
    private Boolean easyApply;
    private Integer applicantCount;
    private Double score;
}
