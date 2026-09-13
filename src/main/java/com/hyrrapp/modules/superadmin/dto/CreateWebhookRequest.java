package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateWebhookRequest {
    @NotBlank(message = "Webhook name is required")
    private String name;

    @NotBlank(message = "URL is required")
    private String url;

    @NotBlank(message = "Events subscription is required")
    private String events;

    private String secretToken;
}
