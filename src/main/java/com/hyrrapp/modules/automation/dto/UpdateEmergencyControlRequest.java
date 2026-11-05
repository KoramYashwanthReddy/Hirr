package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.enums.EmergencyControlType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Request payload to activate or deactivate emergency controls (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEmergencyControlRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "Control type is required")
    private EmergencyControlType controlType;

    @NotBlank(message = "Target identifier is required")
    private String targetIdentifier; // "GLOBAL", action type string, or workflow id

    @NotNull(message = "Active state flag is required")
    private Boolean active;

    @NotBlank(message = "Justification reason is required for emergency control updates")
    private String reason;
}

