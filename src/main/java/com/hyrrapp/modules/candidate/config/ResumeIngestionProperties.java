package com.hyrrapp.modules.candidate.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Configuration properties for secure candidate resume document ingestion (Module 02).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.resume.ingestion")
public class ResumeIngestionProperties {

    /**
     * Maximum allowed resume file size in bytes (default: 10MB = 10485760 bytes).
     */
    private long maxFileSizeBytes = 10L * 1024L * 1024L;

    /**
     * Maximum allowed length for original filenames.
     */
    private int maxFilenameLength = 255;

    /**
     * Supported file extensions (case-insensitive allowlist).
     */
    private List<String> allowedExtensions = List.of(".pdf", ".docx", ".txt");

    /**
     * Supported MIME types.
     */
    private List<String> allowedMimeTypes = List.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/plain"
    );

    /**
     * Maximum active resumes allowed per candidate account.
     */
    private int maxActiveResumes = 10;

    /**
     * Fail-closed policy: reject upload if scanner is enabled but times out or fails.
     */
    private boolean failClosedScanning = true;

    /**
     * Whether exact-content duplicate detection (SHA-256) is enabled.
     */
    private boolean duplicateDetectionEnabled = true;

    /**
     * Maximum uncompressed byte limit for DOCX archives to prevent decompression bombs (50MB).
     */
    private long maxUncompressedDocxBytes = 50L * 1024L * 1024L;
}

