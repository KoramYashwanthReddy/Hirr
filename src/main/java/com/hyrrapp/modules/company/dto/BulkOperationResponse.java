package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationBulkActionType;
import com.hyrrapp.modules.company.entity.VerificationBulkOperationStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkOperationResponse {
    private String operationId;
    private VerificationBulkActionType action;
    private VerificationBulkOperationStatus status;
    private int totalItems;
    private int processedItems;
    private int successfulItems;
    private int failedItems;
    private int skippedItems;
    private String initiatedByEmail;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private List<BulkItemResultDto> results;
}
