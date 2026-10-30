package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationCaseWaiverRequest {

    @NotBlank(message = "Waiver reason is required")
    private String waiverReason;
}

