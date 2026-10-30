package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PracticeCategory;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PracticeSessionDto {
    private Long id;
    private Long planId;
    private String planTitle;
    private Long interviewId;
    private String interviewRound;
    private String title;
    private PracticeCategory practiceCategory;
    private Instant sessionDate;
    private int durationMinutes;
    private String topicsPracticed;
    private String personalReflection;
    private String selfReportedConfidence;
    private Instant createdAt;
}

