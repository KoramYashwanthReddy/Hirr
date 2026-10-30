package com.hyrrapp.modules.interview.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.interview.entity.InterviewType;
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
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleInterviewRequest {

    @NotNull(message = "Scheduled time is required")
    @Future(message = "Scheduled time must be in the future")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime scheduledAt;

    @Min(value = 15, message = "Duration must be at least 15 minutes")
    @Max(value = 480, message = "Duration cannot exceed 480 minutes")
    private Integer durationMinutes;

    @Builder.Default
    private String timezone = "UTC";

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

    private List<Long> interviewerIds;
}

