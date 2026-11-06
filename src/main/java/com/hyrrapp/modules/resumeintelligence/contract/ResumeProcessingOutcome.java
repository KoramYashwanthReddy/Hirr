package com.hyrrapp.modules.resumeintelligence.contract;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Deterministic processing outcome envelope emitted at the conclusion of document extraction and analysis.
 */
@Value
@Builder
public class ResumeProcessingOutcome {
    String jobId;
    Long documentId;
    Long candidateId;
    boolean successful;
    ResumeProcessingStatus finalStatus;
    int extractedCharacterCount;
    int recognizedSectionCount;
    int canonicalSkillsFoundCount;
    int careerTenureMonths;
    long processingDurationMs;
    String errorCode;
    String errorMessage;
    Map<String, Object> metadata;
    Instant completedAt;
}

