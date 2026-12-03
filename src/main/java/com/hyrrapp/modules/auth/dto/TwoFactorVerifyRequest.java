package com.hyrrapp.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
    @Size(max = 128, message = "Temp token is too long")
    private String tempToken;

    /** The 6-digit OTP code entered by the user. */
    @NotBlank(message = "Verification code is required")
    @Pattern(regexp = "^[0-9]{6}$", message = "Verification code must contain exactly six digits")
    private String code;

    /** Trust this browser after this successful OTP verification. */
    private boolean rememberDevice;
}
