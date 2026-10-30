package com.hyrrapp.modules.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStarredItemDto {
    private Long id;
    private Long jobId;
    private String title;
    private String company;
    private Long companyId;
    private String location;
    private String workplaceType;
    private String employmentType;
    private String salary;
    private String status;
    private boolean isAvailable;
    private boolean isStarred;
    private Integer starCount;
    private Long totalStars;
    private LocalDateTime starredAt;
    private LocalDateTime jobCreatedAt;
}
