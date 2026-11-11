package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.AttributionSource;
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
public class EstablishAttributionRequest {

    @NotBlank(message = "Referral token is required")
    @Size(max = 128, message = "Referral token must not exceed 128 characters")
    private String referralToken;

    @Size(max = 150, message = "Candidate email must not exceed 150 characters")
    private String candidateEmail;

    private Long candidateUserId;

    private Long jobId;

    @Builder.Default
    private AttributionSource attributionSource = AttributionSource.REFERRAL_LINK_CLICK;

    @Size(max = 128, message = "Visitor context token must not exceed 128 characters")
    private String visitorContextToken;

    @Size(max = 128, message = "Idempotency key must not exceed 128 characters")
    private String idempotencyKey;
}

