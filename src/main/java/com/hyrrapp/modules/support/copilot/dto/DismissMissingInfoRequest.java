package com.hyrrapp.modules.support.copilot.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DismissMissingInfoRequest {
    @NotBlank(message = "Dismissal reason is required")
    private String reason;
}

