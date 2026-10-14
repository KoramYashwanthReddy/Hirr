package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigAuditRecordDto {
    private Long id;
    private ConfigAuditOperationType operationType;
    private String operationDescription;
    private Long environmentId;
    private Long instanceId;
    private Long configId;
    private Long promotionId;
    private String performedBy;
    private String userRole;
    private String tenantId;
    private String details;
    private String outcome;
    private LocalDateTime createdAt;
}
