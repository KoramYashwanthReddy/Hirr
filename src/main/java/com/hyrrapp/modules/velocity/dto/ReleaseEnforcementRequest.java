package com.hyrrapp.modules.velocity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseEnforcementRequest {

    @NotBlank(message = "Release reason is required")
    private String reason;

    private String notes;
}

