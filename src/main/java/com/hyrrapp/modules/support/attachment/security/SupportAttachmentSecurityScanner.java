package com.hyrrapp.modules.support.attachment.security;

public interface SupportAttachmentSecurityScanner {

    /**
     * Unique operational identifier for this scanner implementation.
     */
    String getScannerName();

    /**
     * Checks if this scanner provider is reachable and active.
     */
    boolean isAvailable();

    /**
     * Executes security inspection on the byte content.
     */
    ScanResult scan(String attachmentId, String filename, String mediaType, byte[] content, String checksum);
}

