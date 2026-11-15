package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReproductionAttemptDto {
    private String attemptId;
    private String reportId;
    private String investigatorId;
    private String investigatorName;
    private String environment;
    private String appVersion;
    private String outcome;
    private String attemptNotes;
    private String blockers;
    private LocalDateTime attemptedAt;
}

