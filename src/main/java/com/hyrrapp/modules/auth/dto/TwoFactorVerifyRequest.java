package com.hyrrapp.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TwoFactorVerifyRequest {

    /** The short-lived temp token returned by the login endpoint when 2FA is required. */
    @NotBlank(message = "Temp token is required")
    private String tempToken;

    /** The 6-digit OTP code entered by the user. */
    @NotBlank(message = "Verification code is required")
    private String code;
}
