package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.NotificationDigestBatch;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationDigestBatchResponse {

    private Long id;
    private Long userId;
    private Long tenantId;
    private String recipientEmail;
    private String batchKey;
    private String frequency;
    private String status;
    private int itemCount;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime windowStart;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime windowEnd;

    private Long deliveryRecordId;
    private String errorReason;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime processedAt;

    public static NotificationDigestBatchResponse fromEntity(NotificationDigestBatch entity) {
        if (entity == null) {
            return null;
        }
        return NotificationDigestBatchResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .tenantId(entity.getTenantId())
                .recipientEmail(entity.getRecipientEmail())
                .batchKey(entity.getBatchKey())
                .frequency(entity.getFrequency())
                .status(entity.getStatus())
                .itemCount(entity.getItemCount())
                .windowStart(entity.getWindowStart())
                .windowEnd(entity.getWindowEnd())
                .deliveryRecordId(entity.getDeliveryRecordId())
                .errorReason(entity.getErrorReason())
                .createdAt(entity.getCreatedAt())
                .processedAt(entity.getProcessedAt())
                .build();
    }
}

