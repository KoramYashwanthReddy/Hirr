package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class InterviewCreateRequest {

    private Long applicationId;

    private InterviewRound round;

    @NotNull(message = "Interview type is required")
    private InterviewType interviewType;

    private String stage;

    @NotNull(message = "Scheduled time is required")
    @Future(message = "Scheduled time must be in the future")
    private LocalDateTime scheduledAt;

    @NotNull(message = "Duration in minutes is required")
    @Min(value = 15, message = "Duration must be at least 15 minutes")
    @Max(value = 480, message = "Duration cannot exceed 480 minutes (8 hours)")
    private Integer durationMinutes;

    private String meetingPlatform;

    @Size(max = 500, message = "Location cannot exceed 500 characters")
    private String location;

    @Size(max = 1000, message = "Meeting link cannot exceed 1000 characters")
    private String meetingLink;

    @Size(max = 200, message = "Interview title cannot exceed 200 characters")
    private String interviewTitle;

    @Size(max = 150, message = "Interviewer name cannot exceed 150 characters")
    private String interviewerName;

    @Email(message = "Interviewer email must be a valid email format")
    @Size(max = 150, message = "Interviewer email cannot exceed 150 characters")
    private String interviewerEmail;

    @Size(max = 2000, message = "Description cannot exceed 2000 characters")
    private String description;

    @Size(max = 2000, message = "Key focus areas cannot exceed 2000 characters")
    private String keyFocusAreas;

    @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
    private String notes;
}
