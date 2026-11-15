package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WithdrawCommunicationRequest {

    @NotBlank(message = "Withdrawal reason is required")
    private String reason;
}

