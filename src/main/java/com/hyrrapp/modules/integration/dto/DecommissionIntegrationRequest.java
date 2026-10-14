package com.hyrrapp.modules.integration.dto;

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
public class DecommissionIntegrationRequest {

    @NotBlank(message = "Decommission reason is required")
    @Size(max = 500, message = "Decommission reason must not exceed 500 characters")
    private String reason;
}
