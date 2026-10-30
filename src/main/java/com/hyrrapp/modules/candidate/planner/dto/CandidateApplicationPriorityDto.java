package com.hyrrapp.modules.candidate.planner.dto;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateApplicationPriorityDto {
    private Long id;
    private Long userId;
    private Long applicationId;
    private String companyName;
    private String jobTitle;
    private String applicationStatus;
    private LocalDate appliedDate;
    private ApplicationPriorityLevel priority;
    private String notes;
    private long openTasksCount;
    private LocalDateTime nextInterviewDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

