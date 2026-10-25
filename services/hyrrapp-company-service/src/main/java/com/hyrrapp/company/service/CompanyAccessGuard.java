package com.hyrrapp.company.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.company.entity.*;
import com.hyrrapp.company.repository.CompanyMemberRepository;
import com.hyrrapp.company.repository.WorkspaceMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyAccessGuard {

    private final CompanyMemberRepository memberRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;

    public CompanyMember enforceCompanyMembership(Long companyId, Long userId, CompanyRole... allowedRoles) {
        if (companyId == null || userId == null) {
            throw new UnauthorizedException("Invalid company or user context");
        }

        Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, userId);
        if (memberOpt.isEmpty()) {
            log.warn("Access denied: User {} is not a member of Company {}", userId, companyId);
            throw new UnauthorizedException("Access denied: You are not a member of this company");
        }

        CompanyMember member = memberOpt.get();
        if (!"ACTIVE".equalsIgnoreCase(member.getStatus())) {
            log.warn("Access denied: Membership status for User {} in Company {} is {}", userId, companyId, member.getStatus());
            throw new UnauthorizedException("Access denied: Company membership is not active");
        }

        if (allowedRoles != null && allowedRoles.length > 0) {
            boolean hasRole = Arrays.asList(allowedRoles).contains(member.getRole());
            if (!hasRole) {
                log.warn("Access denied: User {} in Company {} has role {} but required one of {}",
                        userId, companyId, member.getRole(), Arrays.toString(allowedRoles));
                throw new UnauthorizedException("Access denied: Insufficient company permissions");
            }
        }

        return member;
    }

    public WorkspaceMember enforceWorkspaceAccess(Long workspaceId, Long userId, WorkspaceRole... allowedRoles) {
        if (workspaceId == null || userId == null) {
            throw new UnauthorizedException("Invalid workspace or user context");
        }

        Optional<WorkspaceMember> memberOpt = workspaceMemberRepository.findByWorkspaceIdAndUserId(workspaceId, userId);
        if (memberOpt.isEmpty()) {
            log.warn("Access denied: User {} is not an assigned member of Workspace {}", userId, workspaceId);
            throw new UnauthorizedException("Access denied: You are not assigned to this workspace");
        }

        WorkspaceMember member = memberOpt.get();
        if (!"ACTIVE".equalsIgnoreCase(member.getStatus())) {
            throw new UnauthorizedException("Access denied: Workspace membership is not active");
        }

        if (allowedRoles != null && allowedRoles.length > 0) {
            boolean hasRole = Arrays.asList(allowedRoles).contains(member.getRole());
            if (!hasRole) {
                throw new UnauthorizedException("Access denied: Insufficient workspace permissions");
            }
        }

        return member;
    }
}
