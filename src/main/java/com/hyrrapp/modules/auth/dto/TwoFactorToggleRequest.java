package com.hyrrapp.modules.auth.dto;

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
public class TwoFactorToggleRequest {
    /** Required to re-authenticate before changing 2FA. */
    @NotBlank(message = "Current password is required")
    @Size(max = 128, message = "Current password is too long")
    private String password;
}
