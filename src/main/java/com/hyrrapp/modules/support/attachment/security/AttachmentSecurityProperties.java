package com.hyrrapp.modules.support.attachment.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.support.attachment.security")
public class AttachmentSecurityProperties {

    /**
     * Master toggle for automated attachment security validation and scanning.
     */
    private boolean enabled = true;

    /**
     * Fail-closed policy: if a scanner times out or fails unexpectedly, the file remains unavailable.
     */
    private boolean failClosed = true;

    /**
     * Active scanner provider: 'heuristic', 'clamav', or 'composite'.
     */
    private String scannerProvider = "composite";

    /**
     * Hostname for ClamAV daemon instance (clamd).
     */
    private String clamavHost = "localhost";

    /**
     * Port for ClamAV daemon instance (clamd default 3310).
     */
    private int clamavPort = 3310;

    /**
     * Connection and socket timeout for ClamAV daemon in milliseconds.
     */
    private int clamavTimeoutMs = 3000;

    /**
     * Whether to inspect files for sensitive customer data (payment cards, SSNs, credentials).
     */
    private boolean sensitiveDataDetectionEnabled = true;

    /**
     * Maximum number of entries allowed when inspecting zip/archive attachments.
     */
    private int maxArchiveEntries = 100;

    /**
     * Maximum decompressed size allowed for archives (decompression bomb protection).
     */
    private long maxArchiveTotalBytes = 50 * 1024 * 1024; // 50MB
}

