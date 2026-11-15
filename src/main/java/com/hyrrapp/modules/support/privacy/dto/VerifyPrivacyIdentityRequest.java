package com.hyrrapp.modules.support.privacy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyPrivacyIdentityRequest {

    @NotBlank(message = "Verification token is required")
    private String verificationToken;
}

