package com.hyrrapp.search.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Preflight dependency report assessing readiness of infrastructure components for recovery (Module 52 Scope G).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchRecoveryPreflightReport {

    private String overallStatus; // READY, DEGRADED, BLOCKED
    private boolean postgresAuthoritativeAvailable;
    private long postgresRecordCount;
    private boolean openSearchAvailable;
    private String openSearchClusterHealth;
    private boolean redisCacheAvailable;
    private boolean tombstonesOperational;
    private long activeTombstonesCount;
    private boolean readyForRecovery;

    @Builder.Default
    private Map<String, Object> details = new HashMap<>();

    @Builder.Default
    private LocalDateTime evaluatedAt = LocalDateTime.now();

    public void addDetail(String key, Object value) {
        if (details == null) details = new HashMap<>();
        details.put(key, value);
    }
}

