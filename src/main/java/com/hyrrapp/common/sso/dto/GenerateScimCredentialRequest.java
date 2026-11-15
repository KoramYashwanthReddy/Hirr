package com.hyrrapp.common.sso.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateScimCredentialRequest {
    @NotBlank(message = "Credential name or description is required")
    private String name;

    private Integer validityDays; // e.g. 90, 180, 365
}

