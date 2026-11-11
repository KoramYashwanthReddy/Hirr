package com.hyrrapp.modules.referral.superadmin.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyAuditLogDto {
    private Long id;
    private String policyKey;
    private Integer versionNumber;
    private String action;
    private Long operatorUserId;
    private String operatorEmail;
    private String changeSummary;
    private String diffJson;
    private LocalDateTime createdAt;
}

