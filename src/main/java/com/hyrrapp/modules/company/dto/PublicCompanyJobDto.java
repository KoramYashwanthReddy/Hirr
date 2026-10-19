package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicCompanyJobDto {

    private Long id;
    private Long companyId;
    private String company;
    private String title;
    private String subtitle;
    private String location;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String salaryRange;
    private String description;
    private String responsibilities;
    private String skills;
    private Integer openingsCount;
    private Integer applicationsCount;
    private String applicationDeadline;
    private LocalDateTime createdAt;
    private String applyUrl;
}
