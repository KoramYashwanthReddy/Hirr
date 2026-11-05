package com.hyrrapp.notification.featureflag.dto;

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
public class TenantOverrideRequest {

    @NotNull(message = "Enabled state is required")
    private Boolean enabled;

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}

