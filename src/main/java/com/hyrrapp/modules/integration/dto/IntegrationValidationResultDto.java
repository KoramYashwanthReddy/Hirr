package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationHealthStatus;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationValidationResultDto {
    private Long instanceId;
    private String instanceName;
    private String providerId;
    private boolean adapterImplemented;
    private boolean successful;
    private String statusMessage;
    private IntegrationLifecycleState lifecycleState;
    private IntegrationHealthStatus healthStatus;
    private LocalDateTime checkedAt;
}
