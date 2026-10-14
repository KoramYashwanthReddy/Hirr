package com.hyrrapp.modules.integration.sync.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public class CreateSynchronizationRunRequest {
    @NotBlank
    private String operation;
}
