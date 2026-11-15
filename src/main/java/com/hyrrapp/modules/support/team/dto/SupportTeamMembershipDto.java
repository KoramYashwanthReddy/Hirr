package com.hyrrapp.modules.support.team.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamMembershipDto {
    private String membershipId;
    private String teamId;
    private String teamName;
    private Long userId;
    private String userEmail;
    private String teamRole;
    private String status;
    private String effectiveFrom;
    private String expiresAt;
    private String addedBy;
    private String reason;
    private String createdAt;
}

