package com.hyrrapp.modules.resumeintelligence.quota.dto;

import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingOperationType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReserveQuotaRequest {
    @NotNull(message = "Document ID is required")
    private Long documentId;

    private Long resumeVersionId;
    private String jobKey;
    private String idempotencyKey;

    @Builder.Default
    private Integer quantity = 1;

    @Builder.Default
    private ParsingOperationType operationType = ParsingOperationType.STANDARD_PARSE;
}

