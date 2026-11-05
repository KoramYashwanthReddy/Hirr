package com.hyrrapp.modules.superadmin.operations.dto;

import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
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
public class ProposeConfigurationRequest {
    @NotBlank(message = "Config key is mandatory")
    private String configKey;

    @NotNull(message = "Category is mandatory")
    private ConfigurationCategory category;

    @NotBlank(message = "Proposed value is mandatory")
    private String proposedValue;

    @NotBlank(message = "Justification is mandatory for audit compliance")
    private String justification;
}

