package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Operational health and telemetry snapshot DTO for authorized operators (Module 29).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationOperationalHealthDto {

    private String overallStatus;
    private String databaseStatus;
    private Map<String, Object> connectionPool;
    private Map<String, Object> backgroundJobs;
    private Map<String, Object> statusSync;
    private Map<String, Object> rateLimiter;
    private Map<String, Object> resourceUtilization;
    private LocalDateTime timestamp;
}
