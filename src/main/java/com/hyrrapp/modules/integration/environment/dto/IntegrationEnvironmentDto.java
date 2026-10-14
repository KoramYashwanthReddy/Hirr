package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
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
public class IntegrationEnvironmentDto {
    private Long id;
    private String envKey;
    private String name;
    private EnvironmentType environmentType;
    private String description;
    private EnvironmentLifecycleStatus status;
    private IntegrationScope scope;
    private Long companyId;
    private Long userId;
    private Integer orderIndex;
    private boolean isProduction;
    private Long version;
    private int activeConfigCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
