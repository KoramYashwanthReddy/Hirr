package com.hyrrapp.modules.fraudgovernance.dto;

import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudRuleVersionDto {
    private Long id;
    private Long ruleId;
    private String ruleCode;
    private Integer versionNumber;
    private Long parentVersionId;
    private RuleStatus status;
    private String configJson;
    private String changeSummary;
    private String changeRationale;
    private Long authorUserId;
    private LocalDateTime effectiveFrom;
    private LocalDateTime retiredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

