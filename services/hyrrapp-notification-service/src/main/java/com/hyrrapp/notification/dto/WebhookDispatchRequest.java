package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class WebhookDispatchRequest {

    private Long tenantId;

    @NotBlank
    @Size(max = 1024)
    private String destinationUrl;

    @NotBlank
    @Size(max = 128)
    private String eventType;

    @NotBlank
    @Size(max = 16384)
    private String payload;
}
