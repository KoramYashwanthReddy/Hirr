package com.hyrrapp.modules.messaging.reliability.dto;

import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.enums.FailureCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeadLetterMessageDto {
    private Long id;
    private String dlqId;
    private String eventId;
    private String eventType;
    private Integer eventVersion;
    private String producer;
    private String consumerName;
    private String destination;
    private FailureCategory failureCategory;
    private String failureReason;
    private String errorDetails;
    private Integer attemptCount;
    private String payloadPreview;
    private String payloadReference;
    private DeadLetterStatus status;
    private String tenantId;
    private String correlationId;
    private String traceId;
    private Integer replayCount;
    private LocalDateTime lastReplayedAt;
    private String lastReplayedBy;
    private LocalDateTime quarantinedAt;
    private LocalDateTime updatedAt;
}

