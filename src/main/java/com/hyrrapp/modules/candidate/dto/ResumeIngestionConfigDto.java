package com.hyrrapp.modules.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Public DTO describing supported resume ingestion limits and allowed document formats.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeIngestionConfigDto {
    private List<String> allowedExtensions;
    private List<String> allowedMimeTypes;
    private List<String> supportedFormats;
    private long maxFileSizeBytes;
    private int maxFilenameLength;
    private int maxActiveResumes;
    private boolean duplicateDetectionEnabled;
    private boolean malwareScanningEnabled;
    private boolean failClosedPolicy;
}

