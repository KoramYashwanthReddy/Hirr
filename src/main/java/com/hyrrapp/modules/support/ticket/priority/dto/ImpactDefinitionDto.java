package com.hyrrapp.modules.support.ticket.priority.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImpactDefinitionDto {
    private Long id;
    private String code;
    private String name;
    private String description;
    private String scopeLevel; // USER, COMPANY, PLATFORM
    private int rankOrder;
    private boolean isActive;
    private boolean requiresAdminOverride;
    private boolean customerSelectable;
    private Instant createdAt;
    private Instant updatedAt;
}

