package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationJobFailureCategory;
import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationJobDetailDto {

    private Long id;
    private String jobId;
    private VerificationJobType jobType;
    private VerificationJobStatus status;
    private int priority;
    private Long companyId;
    private String referenceId;
    private String referenceType;
    private String payloadJson;
    private String idempotencyKey;
    private String correlationId;
    private int attempts;
    private int maxAttempts;
    private LocalDateTime scheduledAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String leaseToken;
    private LocalDateTime leaseExpiresAt;
    private String claimedBy;
    private VerificationJobFailureCategory failureCategory;
    private String failureMessage;
    private String stackTrace;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
