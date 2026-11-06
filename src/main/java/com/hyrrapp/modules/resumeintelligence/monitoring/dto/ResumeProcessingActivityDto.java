package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingActivityDto {
    private Long id;
    private String actorEmail;
    private String action;
    private Long jobId;
    private String jobKey;
    private String details;
    private LocalDateTime timestamp;
}

