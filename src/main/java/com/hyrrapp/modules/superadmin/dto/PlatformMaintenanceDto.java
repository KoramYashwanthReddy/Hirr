package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformMaintenanceDto {
    private boolean active;
    private String message;
    private LocalDateTime scheduledStart;
    private LocalDateTime scheduledEnd;
    private String activatedBy;
    private LocalDateTime updatedAt;
}
