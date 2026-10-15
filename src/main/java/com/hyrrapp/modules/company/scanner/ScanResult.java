package com.hyrrapp.modules.company.scanner;

public record ScanResult(ScanStatus status, String details, String threatName) {

    public enum ScanStatus {
        CLEAN,
        INFECTED,
        UNAVAILABLE,
        TIMEOUT,
        ERROR,
        PENDING
    }

    public static ScanResult clean() {
        return new ScanResult(ScanStatus.CLEAN, "Document verified clean; no signatures matched threat database", null);
    }

    public static ScanResult infected(String threatName) {
        return new ScanResult(ScanStatus.INFECTED, "Threat signature identified: " + threatName, threatName);
    }

    public static ScanResult unavailable(String reason) {
        return new ScanResult(ScanStatus.UNAVAILABLE, reason, null);
    }

    public static ScanResult timeout(String details) {
        return new ScanResult(ScanStatus.TIMEOUT, details, null);
    }

    public static ScanResult error(String details) {
        return new ScanResult(ScanStatus.ERROR, details, null);
    }

    public static ScanResult pending(String details) {
        return new ScanResult(ScanStatus.PENDING, details, null);
    }
}
