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
public class TwoFactorResendRequest {

    /** The short-lived temp token identifying this pending 2FA session. */
    @NotBlank(message = "Temp token is required")
    @Size(max = 128, message = "Temp token is too long")
    private String tempToken;
}
