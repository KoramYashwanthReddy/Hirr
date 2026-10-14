package com.hyrrapp.modules.integration.environment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RollbackConfigRequest {

    @NotNull(message = "Target rollback version is required")
    private Integer targetVersion;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
