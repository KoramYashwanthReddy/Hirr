package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DetectionCandidateResponse {

    private Long candidateId;
    private String detectionReference;
    private String detectionSignature;
    private String detectionKey;
    private String errorCategory;
    private String serviceComponent;
    private String endpointTemplate;
    private Integer httpStatus;
    private Integer occurrenceCount;
    private Integer observationWindowHours;
    private LocalDateTime firstObservedAt;
    private LocalDateTime lastObservedAt;
    private String status;
    private String reviewNotes;
    private Long linkedProblemId;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
