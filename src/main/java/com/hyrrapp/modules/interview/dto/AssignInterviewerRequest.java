package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.enums.InterviewerAssignmentRole;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignInterviewerRequest {

    @NotNull(message = "Interviewer ID is required")
    private Long interviewerId;

    @Builder.Default
    private InterviewerAssignmentRole role = InterviewerAssignmentRole.PANEL_MEMBER;

    @Size(max = 1000, message = "Notes cannot exceed 1000 characters")
    private String notes;
}

