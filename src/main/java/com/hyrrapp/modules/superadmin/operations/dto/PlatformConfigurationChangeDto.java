package com.hyrrapp.modules.superadmin.operations.dto;

import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationChangeStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformConfigurationChangeDto {
    private Long id;
    private String changeRef;
    private String configKey;
    private ConfigurationCategory category;
    private String currentValue;
    private String proposedValue;
    private ConfigurationChangeStatus status;
    private Integer version;
    private String requestedBy;
    private String approvedBy;
    private String justification;
    private String rejectionReason;
    private String correlationId;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

