package com.hyrrapp.modules.superadmin.operations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RollbackConfigurationRequest {
    @NotNull(message = "Target version is mandatory")
    private Integer targetVersion;

    @NotBlank(message = "Justification is mandatory")
    private String justification;
}

