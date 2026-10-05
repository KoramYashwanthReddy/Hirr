package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRegistrationEmailOtpVerifyResponse {
    private boolean verified;
    private String email;
    private String verificationSessionToken;
    private LocalDateTime verifiedAt;
    private LocalDateTime expiresAt;
    private String message;
}
