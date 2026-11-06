package com.hyrrapp.modules.candidate.service;

/**
 * Immutable validated resume document payload containing raw bytes, sanitized filename,
 * resolved MIME type, SHA-256 checksum, and detected format.
 */
public record ValidatedResumeFile(
        String rawFilename,
        byte[] bytes,
        String mimeType,
        String checksum,
        String detectedFormat
) {
    public String extension() {
        if (rawFilename != null && rawFilename.lastIndexOf('.') > 0) {
            return rawFilename.substring(rawFilename.lastIndexOf('.')).toLowerCase();
        }
        return "";
    }
}
