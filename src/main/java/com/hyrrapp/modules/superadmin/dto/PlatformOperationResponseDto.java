package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.superadmin.entity.PlatformOperationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformOperationResponseDto {
    private String operationRef;
    private String name;
    private String category;
    private PlatformOperationStatus status;
    private String triggeredBy;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String details;
    private String errorMessage;
}
