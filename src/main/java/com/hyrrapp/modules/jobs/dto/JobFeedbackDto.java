package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.jobs.entity.JobFeedbackCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFeedbackDto {
    private Long id;
    private Long jobId;
    private Long userId;
    private JobFeedbackCategory category;
    private String message;
    private String status;
    private LocalDateTime createdAt;
}
