package com.hyrrapp.modules.support.security.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateAccessRequest {

    @NotBlank(message = "Resource type is required")
    private String resourceType; // TICKET, ATTACHMENT, EXPORT, CONVERSATION, AUDIT

    @NotBlank(message = "Resource ID is required")
    private String resourceId;

    private String targetCompanyId;

    @Builder.Default
    private String operation = "READ"; // READ, UPDATE, DELETE, DOWNLOAD, CLOSE
}

