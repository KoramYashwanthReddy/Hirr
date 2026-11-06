package com.hyrrapp.modules.resumeintelligence.contract;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

/**
 * Representation of a resume intelligence extraction job lifecycle.
 */
@Value
@Builder
public class ResumeExtractionJob {
    String jobId;
    Long documentId;
    Long candidateId;
    ResumeProcessingStatus status;
    String currentStage;
    int attemptCount;
    String lastError;
    Instant createdAt;
    Instant updatedAt;
    Instant completedAt;
}

