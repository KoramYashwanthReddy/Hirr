package com.hyrrapp.modules.referral.privacy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseLegalHoldRequest {

    @NotBlank(message = "releaseReason is required")
    private String releaseReason;
}

