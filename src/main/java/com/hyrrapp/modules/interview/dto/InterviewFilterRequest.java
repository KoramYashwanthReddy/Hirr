package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewFilterRequest {

    private String search;
    private InterviewStatus status;
    private String tab; // "ALL", "UPCOMING", "COMPLETED", "CANCELLED"
    private String jobTitle;
    private String interviewerName;
    private InterviewType interviewType;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 10;

    @Builder.Default
    private String sortBy = "scheduledAt";

    @Builder.Default
    private String sortDir = "DESC";
}
