package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookEventDocDto {
    private String eventType;
    private String category;
    private String description;
    private Map<String, Object> payloadSchema;
    private String samplePayload;
}
