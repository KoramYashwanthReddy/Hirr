package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditIntegrityVerificationResultDto {
    private boolean chainValid;
    private long totalRecordsEvaluated;
    private long validRecordsCount;
    private long tamperedRecordsCount;
    private List<String> corruptedEventReferences;
    private String headRecordHash;
    private LocalDateTime verificationTimestamp;
    private String message;
}
