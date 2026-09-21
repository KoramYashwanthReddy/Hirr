package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyStatsResponse {

    private long totalCompanies;
    private long verifiedCompanies;
    private long pendingVerification;
    private long suspendedCompanies;
    private long activeCompanies;
    private long deletedCompanies;
}
