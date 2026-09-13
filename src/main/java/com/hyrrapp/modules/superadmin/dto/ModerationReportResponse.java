package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationReportResponse {
    private String id;
    private Long numericId;
    private String type;
    private String targetTitle;
    private String targetEmail;
    private Long targetId;
    private String reporter;
    private String reason;
    private String details;
    private String evidence;
    private String status;
    private String assignedTo;
    private String ipAddress;
    private String userAgent;
    private String date;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
