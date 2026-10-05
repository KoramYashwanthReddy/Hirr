package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.InviteMemberRequest;
import com.hyrrapp.modules.company.dto.TeamMemberResponse;
import com.hyrrapp.modules.company.dto.UpdateMemberRoleRequest;

import java.util.List;
import java.util.Map;

import com.hyrrapp.modules.company.dto.TeamMemberDetailResponse;
import com.hyrrapp.modules.company.dto.TeamSectionStatsResponse;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;

import java.util.List;
import java.util.Map;

public interface CompanyTeamService {

    List<TeamMemberResponse> getTeamMembers(Long companyId, User currentUser);

    List<TeamMemberResponse> getTeamMembers(Long companyId, String search, CompanyRole role, String department, CompanyMemberStatus status, User currentUser);

    TeamMemberDetailResponse getTeamMemberDetail(Long companyId, Long memberId, User currentUser);

    TeamSectionStatsResponse getTeamStats(Long companyId, User currentUser);

    TeamMemberResponse inviteMember(Long companyId, InviteMemberRequest request, User currentUser);

    TeamMemberResponse updateMemberRole(Long companyId, Long memberId, UpdateMemberRoleRequest request, User currentUser);

    void removeMember(Long companyId, Long memberId, User currentUser);

    List<TeamMemberResponse> getDeletedMembers(Long companyId, User currentUser);

    TeamMemberResponse restoreMember(Long companyId, Long memberId, User currentUser);

    void permanentlyDeleteMember(Long companyId, Long memberId, User currentUser);

    void sendMemberMessage(Long companyId, Long memberId, com.hyrrapp.modules.company.dto.SendMemberMessageRequest request, User currentUser);

    void sendSecurityReset(Long companyId, Long memberId, User currentUser);

    Map<String, Object> getCompanyDashboardStats(Long companyId, User currentUser);

    com.hyrrapp.modules.company.dto.CompanyOwnerProfileResponse getOwnerProfile(User currentUser);

    com.hyrrapp.modules.company.dto.CompanyOwnerProfileResponse updateOwnerProfile(User currentUser, com.hyrrapp.modules.company.dto.UpdateCompanyOwnerProfileRequest request);
}
