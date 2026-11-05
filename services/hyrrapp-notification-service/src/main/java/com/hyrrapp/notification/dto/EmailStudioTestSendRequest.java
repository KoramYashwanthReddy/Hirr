package com.hyrrapp.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailStudioTestSendRequest {

    private Integer versionNumber;

    @NotBlank(message = "Test recipient email address is required")
    @Size(max = 254, message = "Recipient email must not exceed 254 characters")
    private String recipientEmail;

    private boolean confirmed;

    @Size(max = 120)
    private String idempotencyKey;

    @Size(max = 300)
    private String reason;

    private Map<String, Object> sampleVariables;
}

