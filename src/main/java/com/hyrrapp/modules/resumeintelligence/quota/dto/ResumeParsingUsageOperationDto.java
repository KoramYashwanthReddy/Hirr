package com.hyrrapp.modules.resumeintelligence.quota.dto;

import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingOperationType;
import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingQuotaStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeParsingUsageOperationDto {
    private Long id;
    private Long ledgerId;
    private Long userId;
    private Long documentId;
    private Long resumeVersionId;
    private String jobKey;
    private String idempotencyKey;
    private ParsingQuotaStatus status;
    private int quantity;
    private ParsingOperationType operationType;
    private String reason;
    private LocalDateTime reservedAt;
    private LocalDateTime settledAt;
    private LocalDateTime createdAt;
}

