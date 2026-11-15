package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkaroundResponse {

    private Long workaroundId;
    private String workaroundReference;
    private Long problemId;
    private String title;
    private String description;
    private String applicabilityConditions;
    private String implementationInstructions;
    private String knownLimitations;
    private String safetyConsiderations;
    private String status;
    private String createdById;
    private String createdByName;
    private String reviewedById;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
