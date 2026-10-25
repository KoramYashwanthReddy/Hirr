package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerPlatformOperationRequest {

    @NotBlank(message = "Operation category is mandatory")
    private String category;

    private String name;
    private String details;
}
