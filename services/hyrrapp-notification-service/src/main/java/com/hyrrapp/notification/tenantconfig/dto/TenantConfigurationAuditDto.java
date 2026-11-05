package com.hyrrapp.notification.tenantconfig.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantConfigurationAuditDto {

    private Long id;
    private Long tenantId;
    private String action;
    private String actor;
    private String previousStateJson;
    private String newStateJson;
    private String reason;
    private Long revision;
    private String correlationId;
    private LocalDateTime timestamp;
}

