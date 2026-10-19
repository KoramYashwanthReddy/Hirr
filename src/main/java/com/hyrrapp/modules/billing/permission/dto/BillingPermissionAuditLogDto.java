package com.hyrrapp.modules.billing.permission.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingPermissionAuditLogDto {
    private Long id;
    private Long companyId;
    private Long userId;
    private String userEmail;
    private String action;
    private String permission;
    private String actorEmail;
    private String details;
    private LocalDateTime createdAt;
}
