package com.hyrrapp.modules.integration.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class AiScreeningRequest {
    @NotBlank(message = "prompt is required")
    @Size(max = 12000, message = "prompt must be 12000 characters or fewer")
    private String prompt;
}
