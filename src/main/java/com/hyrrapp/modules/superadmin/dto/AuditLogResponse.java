package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogResponse {

    private Long id;
    private Long actorId;
    private String actorEmail;
    private Long targetId;
    private String targetEmail;
    private String action;
    private String details;
    private String ipAddress;
    private LocalDateTime timestamp;

    public static AuditLogResponse fromEntity(SuperAdminAuditLog entity) {
        if (entity == null) {
            return null;
        }
        return AuditLogResponse.builder()
                .id(entity.getId())
                .actorId(entity.getActorId())
                .actorEmail(entity.getActorEmail())
                .targetId(entity.getTargetId())
                .targetEmail(entity.getTargetEmail())
                .action(entity.getAction())
                .details(entity.getDetails())
                .ipAddress(entity.getIpAddress())
                .timestamp(entity.getTimestamp())
                .build();
    }
}
