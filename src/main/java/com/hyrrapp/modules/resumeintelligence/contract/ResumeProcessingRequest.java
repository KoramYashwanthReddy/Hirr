package com.hyrrapp.modules.resumeintelligence.contract;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

/**
 * Immutable typed integration contract representing a request to process an ingested resume.
 */
@Value
@Builder
public class ResumeProcessingRequest {
    Long documentId;
    Long candidateId;
    String storagePath;
    String filename;
    String mimeType;
    long fileSizeBytes;
    String checksumSha256;
    int versionNumber;
    boolean primaryResume;
    String priority;
    Instant requestedAt;
}

