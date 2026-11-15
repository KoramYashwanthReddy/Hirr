package com.hyrrapp.modules.support.authorization.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessDenialLogDto {
    private String denialId;
    private Long userId;
    private String userEmail;
    private String permissionId;
    private String resourceType;
    private String resourceId;
    private String scopeType;
    private String scopeId;
    private String denialReason;
    private String clientIp;
    private String timestamp;
}

