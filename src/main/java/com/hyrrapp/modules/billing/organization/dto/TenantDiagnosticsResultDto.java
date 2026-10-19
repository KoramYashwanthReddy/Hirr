package com.hyrrapp.modules.billing.organization.dto;

import com.hyrrapp.modules.billing.organization.TenantDiagnosticsLogEntity;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantDiagnosticsResultDto {
    private long totalIssuesFound;
    private long criticalCount;
    private long warningCount;
    private long openIssuesCount;
    private List<TenantDiagnosticsLogEntity> issues;
}
