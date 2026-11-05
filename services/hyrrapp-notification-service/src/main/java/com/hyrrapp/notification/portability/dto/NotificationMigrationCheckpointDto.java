package com.hyrrapp.notification.portability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationMigrationCheckpointDto {

    private Long id;
    private String migrationVersion;
    private String description;
    private String appliedBy;
    private Long executionTimeMs;
    private String integrityStatus;
    private String checksum;
    private LocalDateTime createdAt;
}

