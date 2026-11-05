package com.hyrrapp.search.governance.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Audit record of a configuration version in HUSP (Module 57).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchConfigVersionRecord {

    private long version;
    private LocalDateTime timestamp;
    private String actorEmail;
    private String changeReason;
    private String changeSummary;
    private SearchCentralizedConfigSnapshot snapshot;
}

