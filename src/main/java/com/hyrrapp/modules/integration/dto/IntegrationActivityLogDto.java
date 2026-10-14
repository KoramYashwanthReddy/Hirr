package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationActivityLogDto {
    private Long id;
    private Long instanceId;
    private String providerId;
    private IntegrationActivityType eventType;
    private IntegrationLifecycleState previousStatus;
    private IntegrationLifecycleState newStatus;
    private String performedBy;
    private String userRole;
    private IntegrationScope scope;
    private String details;
    private LocalDateTime createdAt;
}
