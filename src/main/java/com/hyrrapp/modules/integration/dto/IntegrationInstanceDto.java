package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationInstanceDto {
    private Long id;
    private String instanceKey;
    private String providerId;
    private String providerName;
    private IntegrationCategory providerCategory;
    private String name;
    private IntegrationScope scope;
    private Long companyId;
    private String companyName;
    private Long userId;
    private String userName;
    private IntegrationLifecycleState status;
    private boolean enabled;
    private String configMetadata;
    private String statusMessage;
    private LocalDateTime lastHealthCheckedAt;
    private LocalDateTime lastValidatedAt;
    private String lastValidationStatus;
    private String lastErrorSummary;
    private com.hyrrapp.modules.integration.model.IntegrationHealthStatus healthStatus;
    private boolean adapterImplemented;
    private LocalDateTime decommissionedAt;
    private String decommissionReason;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Set<IntegrationLifecycleState> permittedNextStates;
}
