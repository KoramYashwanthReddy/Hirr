package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.PromotionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromotionResultDto {

    private Long promotionId;
    private Long sourceEnvId;
    private Long targetEnvId;
    private Long instanceId;
    private Long sourceConfigId;
    private Long targetConfigId;
    private Integer targetConfigVersion;
    private PromotionStatus status;
    private ConfigValidationStatus validationResult;
    private String changeSummary;
    private String failureReason;
    private String promotedBy;
    private LocalDateTime completedAt;
}
