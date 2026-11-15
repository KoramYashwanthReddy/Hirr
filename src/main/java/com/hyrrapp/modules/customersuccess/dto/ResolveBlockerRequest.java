package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveBlockerRequest {

    @NotBlank(message = "resolutionSummary is required")
    private String resolutionSummary;
}

