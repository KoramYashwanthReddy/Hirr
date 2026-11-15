package com.hyrrapp.modules.support.attachment.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanResult {

    public enum ScanOutcome {
        CLEAN,
        INFECTED,
        SUSPICIOUS,
        UNSUPPORTED,
        ERROR,
        TIMEOUT
    }

    private ScanOutcome outcome;
    private String scannerName;
    private String scannerVersion;
    private String details;
    private boolean quarantineRecommended;
    private boolean sensitiveDataDetected;
    private String sensitiveDataCategory;
    private long durationMs;
    private String contentChecksum;
    private Instant scannedAt;

    public static ScanResult clean(String scannerName, String checksum, long durationMs) {
        return ScanResult.builder()
                .outcome(ScanOutcome.CLEAN)
                .scannerName(scannerName)
                .details("CLEAN_NO_THREATS_DETECTED")
                .quarantineRecommended(false)
                .contentChecksum(checksum)
                .durationMs(durationMs)
                .scannedAt(Instant.now())
                .build();
    }

    public static ScanResult infected(String scannerName, String threatName, String checksum, long durationMs) {
        return ScanResult.builder()
                .outcome(ScanOutcome.INFECTED)
                .scannerName(scannerName)
                .details("MALWARE_DETECTED: " + threatName)
                .quarantineRecommended(true)
                .contentChecksum(checksum)
                .durationMs(durationMs)
                .scannedAt(Instant.now())
                .build();
    }

    public static ScanResult suspicious(String scannerName, String reason, String checksum, long durationMs) {
        return ScanResult.builder()
                .outcome(ScanOutcome.SUSPICIOUS)
                .scannerName(scannerName)
                .details("SUSPICIOUS_CHARACTERISTICS: " + reason)
                .quarantineRecommended(true)
                .contentChecksum(checksum)
                .durationMs(durationMs)
                .scannedAt(Instant.now())
                .build();
    }

    public static ScanResult error(String scannerName, String errorMsg, String checksum, long durationMs) {
        return ScanResult.builder()
                .outcome(ScanOutcome.ERROR)
                .scannerName(scannerName)
                .details("SCANNER_ERROR: " + errorMsg)
                .quarantineRecommended(false)
                .contentChecksum(checksum)
                .durationMs(durationMs)
                .scannedAt(Instant.now())
                .build();
    }

    public static ScanResult timeout(String scannerName, String checksum, long durationMs) {
        return ScanResult.builder()
                .outcome(ScanOutcome.TIMEOUT)
                .scannerName(scannerName)
                .details("SCANNER_TIMEOUT_EXCEEDED")
                .quarantineRecommended(false)
                .contentChecksum(checksum)
                .durationMs(durationMs)
                .scannedAt(Instant.now())
                .build();
    }
}

