package com.hyrrapp.modules.support.attachment.security;

public interface AttachmentValidationPipeline {

    record PipelineResult(
            String status,                 // AVAILABLE, QUARANTINED, REJECTED, SCAN_FAILED
            String validationStatus,       // PASSED, FAILED, SUSPICIOUS
            String scanStatus,             // CLEAN, INFECTED, SUSPICIOUS, ERROR, TIMEOUT
            String scannerName,
            String scanDetails,
            String quarantineReason,
            boolean sensitiveDataDetected,
            String sensitiveDataCategory,
            long durationMs
    ) {
        public boolean isDownloadable() {
            return "AVAILABLE".equalsIgnoreCase(status)
                    && "PASSED".equalsIgnoreCase(validationStatus)
                    && "CLEAN".equalsIgnoreCase(scanStatus);
        }
    }

    PipelineResult processAttachment(String attachmentId, String filename, String declaredMediaType, byte[] content, String checksum);
}

