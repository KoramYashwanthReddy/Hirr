package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToggleMaintenanceRequest {
    @NotNull(message = "Enabled flag is mandatory")
    private Boolean enabled;

    private String message;
    private String reason;
    private LocalDateTime scheduledStart;
    private LocalDateTime scheduledEnd;
}
