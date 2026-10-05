package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRegistrationEmailOtpSendResponse {
    private String email;
    private String emailTypeSignal; // BUSINESS_EMAIL, PERSONAL_EMAIL, DISPOSABLE_EMAIL, UNKNOWN_EMAIL_TYPE
    private String status;
    private String message;
    private Integer cooldownSeconds;
    private Integer expiresInSeconds;
}
