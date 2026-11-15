package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevokeAccessGrantRequest {

    @NotBlank(message = "Revocation reason is required")
    private String reason;
}

