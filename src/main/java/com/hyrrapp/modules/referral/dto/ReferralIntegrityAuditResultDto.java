package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralIntegrityAuditResultDto {
    private String auditRunId;
    private Long companyId;
    private boolean valid;
    private int totalRecordsAudited;
    private int violationsFound;
    private int autoRemediatedCount;
    private int quarantinedCount;
    private List<String> verifiedInvariants;
    private List<String> issuesFound;
    private Map<String, Integer> violationsByType;
    private LocalDateTime auditTimestamp;
}

