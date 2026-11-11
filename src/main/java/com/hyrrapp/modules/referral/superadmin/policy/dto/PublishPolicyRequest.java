package com.hyrrapp.modules.referral.superadmin.policy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishPolicyRequest {

    @NotBlank(message = "Publication rationale is mandatory for governance audit")
    private String changeRationale;

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveUntil;
}

