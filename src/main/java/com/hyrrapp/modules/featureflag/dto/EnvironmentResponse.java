package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentResponse {

    private Long id;
    private String name;
    private String key;
    private String description;
    private EnvironmentStatus status;
    private boolean isDefault;
    private Long version;
    private long totalFlagsCount;
    private long enabledFlagsCount;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime archivedAt;
}
