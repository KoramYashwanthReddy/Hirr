package com.hyrrapp.common.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketLifecycleVerificationDto {
    private String fromStatus;
    private String toStatus;
    private List<String> allowedRoles;
    private boolean valid;
    private boolean requiresReason;
    private String message;
}

