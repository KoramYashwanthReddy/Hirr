package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransitionResolutionStatusRequest {

    @NotBlank(message = "Status is required")
    private String status;

    private String rationale;
}

