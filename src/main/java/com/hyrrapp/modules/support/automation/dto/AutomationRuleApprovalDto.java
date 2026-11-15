package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRuleApprovalDto {

    private String approvalId;
    private String ruleId;
    private int versionNumber;
    private String decision;
    private Long approverId;
    private String approverName;
    private String comments;
    private LocalDateTime decidedAt;
}

