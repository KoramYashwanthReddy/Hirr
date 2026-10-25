package com.hyrrapp.modules.user.dto.governance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileGovernanceOverviewResponse {
    private long totalUsers;
    private long activeUsers;
    private long suspendedUsers;
    private long deletedUsers;
    private long pendingVerifications;
    private long pendingDeletions;
    private long pendingCorrections;
    private int averageProfileCompletion;
}
