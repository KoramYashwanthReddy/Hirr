package com.hyrrapp.modules.superadmin.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyControlToggleRequest {
    @NotBlank(message = "Control type is mandatory (e.g. WORKFLOW_KILL_SWITCH, MAINTENANCE_MODE)")
    private String controlType;

    private boolean active;

    @NotBlank(message = "Reason is mandatory for emergency audit trail")
    private String reason;
}

