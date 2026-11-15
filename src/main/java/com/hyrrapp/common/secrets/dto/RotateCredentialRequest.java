package com.hyrrapp.common.secrets.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RotateCredentialRequest {

    @NotBlank(message = "secretKey must not be blank")
    private String secretKey;

    @NotBlank(message = "newSecretValue must not be blank")
    private String newSecretValue;

    @Builder.Default
    private Integer overlapWindowMinutes = 1440; // 24 hours default overlap

    private String reason;
}

