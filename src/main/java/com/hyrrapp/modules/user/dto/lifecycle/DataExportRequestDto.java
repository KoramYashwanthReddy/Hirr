package com.hyrrapp.modules.user.dto.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataExportRequestDto {
    private Long id;
    private String status;
    private String exportFormat;
    private String downloadUrl;
    private Long fileSizeBytes;
    private LocalDateTime expiresAt;
    private String failureReason;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
