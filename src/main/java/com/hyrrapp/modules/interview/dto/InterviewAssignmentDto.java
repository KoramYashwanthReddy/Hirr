package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.enums.InterviewerAssignmentRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewAssignmentDto {
    private Long id;
    private Long interviewId;
    private Long companyId;
    private Long interviewerId;
    private String interviewerName;
    private String interviewerEmail;
    private InterviewerAssignmentRole role;
    private AssignmentStatus status;
    private Long assignedByUserId;
    private String notes;
    private String reassignmentReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

