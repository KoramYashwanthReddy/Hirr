package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload to initiate a privileged action requiring dual-control approval.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitPrivilegedActionRequest {

    @NotNull(message = "Action type is required")
    private PrivilegedActionType actionType;

    @NotBlank(message = "Target entity type is required")
    private String targetEntityType;

    @NotBlank(message = "Target entity ID is required")
    private String targetEntityId;

    private String targetEntityReference;

    private Long companyId;

    @NotBlank(message = "Request reason is required")
    @Size(min = 10, max = 2000, message = "Request justification must be between 10 and 2000 characters")
    private String requestReason;

    private String proposedPayloadJson;
}

