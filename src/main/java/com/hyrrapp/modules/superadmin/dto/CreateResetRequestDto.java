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
public class CreateResetRequestDto {

    @NotBlank(message = "Target scope is mandatory")
    private String targetScope;

    @NotBlank(message = "Reason is mandatory for controlled platform resets")
    private String reason;
}
