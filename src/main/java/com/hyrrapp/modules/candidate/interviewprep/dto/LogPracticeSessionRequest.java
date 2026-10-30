package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PracticeCategory;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LogPracticeSessionRequest {

    private Long planId;

    private Long interviewId;

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @NotNull(message = "Practice category is required")
    private PracticeCategory practiceCategory;

    private Instant sessionDate;

    @NotNull(message = "Duration is required")
    @Min(value = 1, message = "Duration must be at least 1 minute")
    private Integer durationMinutes;

    @Size(max = 2000, message = "Topics practiced must not exceed 2000 characters")
    private String topicsPracticed;

    @Size(max = 4000, message = "Personal reflection must not exceed 4000 characters")
    private String personalReflection;

    @Size(max = 32, message = "Confidence must not exceed 32 characters")
    private String selfReportedConfidence;
}

