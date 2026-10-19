package com.hyrrapp.modules.billing.exception.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevokeSubscriptionExceptionRequest {

    @NotBlank(message = "Revocation reason is mandatory")
    private String reason;
}
