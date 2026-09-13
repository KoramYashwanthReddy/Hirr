package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.common.api.PageResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyTeamResponse {
    private long totalMembers;
    private long activeMembers;
    private long pendingInvitations;
    private long inactiveMembers;
    private PageResponse<CompanyTeamMemberDto> members;
}
