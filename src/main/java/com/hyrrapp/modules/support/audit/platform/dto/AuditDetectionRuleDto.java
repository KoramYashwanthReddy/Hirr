package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditDetectionRuleDto {

    private String ruleId;
    private String ruleName;
    private String ruleCategory;
    private Integer threshold;
    private Integer windowMinutes;
    private List<String> applicableEvents;
    private String severity;
    private Boolean isEnabled;
    private Instant createdAt;
    private Instant updatedAt;
}

