package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrityVerificationResultDto {
    private Long runId;
    private Long companyId;
    private Long totalRecordsChecked;
    private IntegrityVerificationStatus status;
    private String lastVerifiedHash;
    private Long tamperedRecordId;
    private Long tamperedSequenceNumber;
    private String brokenLinkDetails;
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private String message;
}
