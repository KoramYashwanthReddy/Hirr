package com.hyrrapp.common.iam.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepUpReauthVerifyRequest {
    @NotBlank(message = "Operation scope is required")
    private String operationScope;

    @NotBlank(message = "Password or OTP credential verification is required")
    private String credential;

    private com.hyrrapp.mfa.JdbcFactors.Proof proof;

    public StepUpReauthVerifyRequest(String operationScope, String credential) {
        this.operationScope = operationScope;
        this.credential = credential;
    }
}

