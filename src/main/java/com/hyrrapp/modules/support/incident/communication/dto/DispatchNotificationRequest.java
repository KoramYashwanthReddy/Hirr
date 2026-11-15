package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispatchNotificationRequest {

    @NotBlank(message = "Delivery channel is required")
    private String deliveryChannel;

    @NotBlank(message = "Recipient type is required")
    private String recipientType;

    @NotBlank(message = "Recipient target is required")
    private String recipientTarget;
}

