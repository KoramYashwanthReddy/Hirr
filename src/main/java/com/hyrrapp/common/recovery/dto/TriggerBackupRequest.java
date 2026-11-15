package com.hyrrapp.common.recovery.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerBackupRequest {

    @NotBlank(message = "policyId is required")
    private String policyId;

    private String backupType; // FULL, INCREMENTAL
}

