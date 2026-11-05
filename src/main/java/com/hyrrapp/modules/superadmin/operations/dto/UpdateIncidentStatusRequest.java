package com.hyrrapp.modules.superadmin.operations.dto;

import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateIncidentStatusRequest {
    @NotNull(message = "Target status is mandatory")
    private IncidentLifecycleStatus targetStatus;

    private String note;
    private String rootCause;
    private String resolutionSummary;
}

