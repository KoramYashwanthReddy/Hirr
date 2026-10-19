package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Super Admin sensitive action result payload with audit tracking information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminAdminActionResultDto {

    private boolean success;
    private String actionType;
    private String targetIdentifier;
    private String message;
    private String outcomeState;
    private Long auditEventId;
    private LocalDateTime timestamp;
}
