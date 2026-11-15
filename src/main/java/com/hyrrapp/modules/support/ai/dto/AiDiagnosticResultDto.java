package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiDiagnosticResultDto {
    private String providerId;
    private boolean isSuccess;
    private String status;
    private Long latencyMs;
    private String message;
    private String errorCategory;
    private LocalDateTime checkedAt;
}

