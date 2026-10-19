package com.hyrrapp.modules.billing.exception.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RejectSubscriptionExceptionRequest {

    @NotBlank(message = "Rejection reason is mandatory")
    private String reason;
}
