package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyAuditStatsResponse {
    private long totalEvents;
    private long securityActions;
    private long teamOperations;
    private long recruitmentChanges;
}
