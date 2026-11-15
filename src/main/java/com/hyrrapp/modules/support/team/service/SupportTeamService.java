package com.hyrrapp.modules.support.team.service;

import com.hyrrapp.modules.support.team.dto.*;

import java.util.List;
import java.util.Optional;

public interface SupportTeamService {

    SupportTeamSummaryDto getSummary();

    List<SupportTeamDto> getTeams(String status, String scopeType, String department);

    Optional<SupportTeamDto> getTeamById(String teamId);

    SupportTeamDto createTeam(CreateSupportTeamRequest request, String actingAdmin);

    Optional<SupportTeamDto> updateTeam(String teamId, UpdateSupportTeamRequest request, String actingAdmin);

    Optional<SupportTeamDto> updateTeamStatus(String teamId, UpdateSupportTeamStatusRequest request, String actingAdmin);

    List<SupportTeamMembershipDto> getTeamMembers(String teamId, String status);

    SupportTeamMembershipDto addTeamMember(String teamId, AddTeamMemberRequest request, String actingAdmin);

    Optional<SupportTeamMembershipDto> updateMemberStatus(String teamId, String membershipId, UpdateTeamMemberStatusRequest request, String actingAdmin);

    List<SupportTeamAuditLogDto> getTeamAuditHistory(String teamId);

    List<SupportTeamMembershipDto> getUserTeamMemberships(Long userId);

    boolean isUserMemberOfTeam(Long userId, String teamId);

    boolean canUserAccessTeamScope(Long userId, String teamId);
}

