package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateSmtpConfigRequest {
    @NotBlank(message = "Host is required")
    private String smtpHost;

    @NotNull(message = "Port is required")
    private Integer smtpPort;

    @NotBlank(message = "Username is required")
    private String smtpUsername;

    private String smtpPassword;

    private String encryption; // TLS, SSL, NONE
}
