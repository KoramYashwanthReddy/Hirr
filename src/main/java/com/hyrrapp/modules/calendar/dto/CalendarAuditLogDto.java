package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarAuditLogDto {
    private Long id;
    private String actorEmail;
    private String actorRole;
    private String action;
    private String resourceType;
    private String resourceId;
    private Long companyId;
    private String companyName;
    private String outcome;
    private String severity;
    private String message;
    private String changeSummary;
    private String errorCode;
    private String ipAddress;
    private String correlationId;
    private LocalDateTime timestamp;
}
