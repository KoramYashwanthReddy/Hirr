package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise typed configuration properties for local and cloud document storage paths.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.storage")
public class StorageProperties {

    /**
     * File storage directory for candidate profile documents and resumes.
     */
    private String documents = "data/documents";

    /**
     * File storage directory for company logos, banners, and branding assets.
     */
    private String branding = "data/company-branding";

    /**
     * File storage directory for customer billing invoices and receipts.
     */
    private String invoices = "data/invoices";

    /**
     * Private secure file storage directory for search result export reports (Module 74).
     */
    private String reports = "data/reports";

    /**
     * Private secure file storage directory for customer support ticket attachments (Module 37).
     */
    private String attachments = "data/support-attachments";
}
