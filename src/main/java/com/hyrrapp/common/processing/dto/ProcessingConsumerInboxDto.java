package com.hyrrapp.common.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingConsumerInboxDto {
    private Long id;
    private String consumerId;
    private String eventId;
    private String handlerName;
    private String status;
    private String responseHash;
    private Long tenantId;
    private Instant createdAt;
    private Instant processedAt;
}

