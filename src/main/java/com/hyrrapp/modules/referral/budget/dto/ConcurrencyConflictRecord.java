package com.hyrrapp.modules.referral.budget.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConcurrencyConflictRecord {
    private String conflictType;
    private String resourceType;
    private String resourceKey;
    private String description;
    private LocalDateTime occurredAt;
}

