package com.hyrrapp.modules.referral.superadmin.killswitch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeactivateEmergencyControlRequest {

    @NotBlank(message = "Deactivation reason is mandatory for operational audit and governance")
    @Size(min = 5, max = 1000, message = "Reason must be between 5 and 1000 characters")
    private String reason;

    @Size(max = 100, message = "Incident reference cannot exceed 100 characters")
    private String incidentReference;

    /**
     * Optional expected version for optimistic locking verification.
     */
    private Long expectedVersion;
}

