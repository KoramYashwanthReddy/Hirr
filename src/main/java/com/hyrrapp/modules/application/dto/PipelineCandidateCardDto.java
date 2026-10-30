package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PipelineCandidateCardDto {

    private Long id;                  // Application ID
    private String appId;             // Formatted ID (e.g. HIR-1001)
    private Long candidateId;         // User ID
    private String name;              // Candidate Name
    private String email;             // Candidate Email
    private Long jobId;
    private String job;               // Job Title
    private String location;
    private String experience;
    private String stage;             // Current Stage Name / Code
    private ApplicationStatus status; // Enum status
    private LocalDate appliedDate;
    private LocalDateTime appliedAt;
    private Long daysInStage;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long assignedHiringManagerId;
    private String assignedHiringManagerName;
    private String candidateTags;
    private String nextAction;
    private LocalDateTime nextActionDueAt;
    private boolean isNextActionOverdue;
    private Integer openTaskCount;
    private Integer commentCount;
    private Integer evaluationCount;
    private Double averageRating;
    private String interviewStatus;
    private LocalDateTime nextInterviewAt;
    private Integer matchScore;
    private Long version;
}
