package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.InterviewRound;
import com.hyrrapp.interview.entity.InterviewType;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewCreateRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    private Long jobId;

    @NotNull(message = "Candidate ID is required")
    private Long candidateId;

    private Long workspaceId;

    @NotNull(message = "Interview round is required")
    private InterviewRound round;

    @NotNull(message = "Interview type is required")
    private InterviewType interviewType;

    @NotBlank(message = "Interview title is required")
    private String interviewTitle;

    private String description;

    @NotNull(message = "Scheduled time is required")
    @Future(message = "Interview must be scheduled in the future")
    private LocalDateTime scheduledAt;

    @NotNull(message = "Duration in minutes is required")
    @Positive(message = "Duration must be greater than zero")
    private Integer durationMinutes;

    private String timezone;

    private String location;

    private String meetingPlatform;

    private String keyFocusAreas;

    private String notes;

    private List<InterviewParticipantRequest> participants;
}
