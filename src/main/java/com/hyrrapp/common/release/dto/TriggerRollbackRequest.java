package com.hyrrapp.common.release.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerRollbackRequest {
    private String targetReleaseId;

    @NotBlank(message = "Rollback reason is required")
    private String rollbackReason;

    @NotBlank(message = "Authorizer is required")
    private String authorizer;

    private String twoPersonAuthorizer;

    private Boolean forceRollback;

    private String notes;
}

