package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferWithdrawalRequest {

    @NotBlank(message = "withdrawalReason is required")
    private String withdrawalReason;
}

