package com.hyrrapp.modules.webhook.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record UpdateWebhookEndpointRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @NotBlank @Size(max = 1000) String url,
        @NotEmpty @Size(max = 20) Set<@NotBlank String> events,
        @NotNull Integer configVersion
) {}
