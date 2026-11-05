package com.hyrrapp.search.privacy;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for HUSP search security, privacy, and data deletion (Module 44).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.privacy")
public class SearchPrivacyProperties {

    /**
     * Whether PII and credential masking in logs and audits is enabled.
     */
    private boolean maskingEnabled = true;

    /**
     * Number of days to retain deletion tombstones before garbage collection.
     */
    private int tombstoneRetentionDays = 90;

    /**
     * Whether anti-resurrection guards strictly reject stale Kafka events for deleted entities.
     */
    private boolean antiResurrectionEnabled = true;

    /**
     * Maximum length of user search query before masking/truncation in audit logs.
     */
    private int maxAuditQueryLength = 200;
}

