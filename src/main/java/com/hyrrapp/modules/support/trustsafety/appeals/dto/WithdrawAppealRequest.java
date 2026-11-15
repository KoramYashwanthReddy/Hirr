package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WithdrawAppealRequest {

    @NotBlank(message = "Withdrawal reason is required")
    private String withdrawalReason;
}

