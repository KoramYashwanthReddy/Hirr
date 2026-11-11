package com.hyrrapp.modules.referral.hiring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevokeJoiningRequest {

    @NotBlank(message = "revocationReason is required")
    @Size(max = 2000)
    private String revocationReason;
}

