package com.hyrrapp.notification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookDispatchRequest {

    private Long tenantId;

    @NotBlank
    private String destinationUrl;

    @NotBlank
    private String eventType;

    @NotBlank
    private String payload;
}
