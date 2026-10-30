package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.InterviewType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanInterviewForApplicationRequest {

    @NotNull(message = "Plan round ID is required")
    private Long planRoundId;

    @NotNull(message = "Scheduled time is required")
    private LocalDateTime scheduledAt;

    private Integer durationMinutes;

    @Builder.Default
    private InterviewType interviewType = InterviewType.VIDEO;

    @Size(max = 500, message = "Location cannot exceed 500 characters")
    private String location;

    @Size(max = 1000, message = "Meeting link cannot exceed 1000 characters")
    private String meetingLink;

    @Size(max = 100, message = "Meeting platform cannot exceed 100 characters")
    private String meetingPlatform;

    @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
    private String notes;
}

