package com.hyrrapp.modules.company.security;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Optional;

/**
 * Centralized Enterprise Authorization Evaluator for Company-Scoped Operations.
 * Handles company isolation, company-scoped role resolution, active membership checks,
 * and service-level or SpEL method-security assertions.
 */
@Slf4j
@Service("companySecurity")
@RequiredArgsConstructor
public class CompanySecurityEvaluator {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;

    public User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user credentials are no longer valid"));
    }

    @Transactional(readOnly = true)
    public boolean hasActiveMembership(Long companyId) {
        if (companyId == null) return false;
        try {
            User user = resolveCurrentUser();
            if (!user.isEnabled()) return false;
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
                return true;
            }
            return companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .filter(m -> m.getCompany() != null
                            && !Boolean.TRUE.equals(m.getCompany().getDeleted())
                            && !"DELETED".equalsIgnoreCase(m.getCompany().getStatus())
                            && !"SUSPENDED".equalsIgnoreCase(m.getCompany().getStatus()))
                    .isPresent();
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public boolean hasCompanyRole(Long companyId, String... roleNames) {
        if (companyId == null || roleNames == null || roleNames.length == 0) return false;
        try {
            User user = resolveCurrentUser();
            if (!user.isEnabled()) return false;
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
                return true;
            }
            Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .filter(m -> m.getCompany() != null
                            && !Boolean.TRUE.equals(m.getCompany().getDeleted())
                            && !"DELETED".equalsIgnoreCase(m.getCompany().getStatus())
                            && !"SUSPENDED".equalsIgnoreCase(m.getCompany().getStatus()));

            if (memberOpt.isEmpty()) return false;

            CompanyRole userRole = memberOpt.get().getRole();
            if (userRole == null) return false;

            return Arrays.stream(roleNames).anyMatch(r -> matchesRole(userRole, r));
        } catch (Exception e) {
            return false;
        }
    }

    private boolean matchesRole(CompanyRole memberRole, String requestedRole) {
        if (requestedRole == null) return false;
        String clean = requestedRole.trim().toUpperCase();
        if (clean.startsWith("ROLE_")) {
            clean = clean.substring(5);
        }
        if (memberRole.name().equalsIgnoreCase(clean)) return true;
        if (memberRole == CompanyRole.COMPANY_OWNER && "OWNER".equalsIgnoreCase(clean)) return true;
        if (memberRole == CompanyRole.COMPANY_ADMIN && "ADMIN".equalsIgnoreCase(clean)) return true;
        return false;
    }

    @Transactional(readOnly = true)
    public boolean isCompanyOwner(Long companyId) {
        return hasCompanyRole(companyId, "COMPANY_OWNER", "OWNER");
    }

    @Transactional(readOnly = true)
    public boolean isCompanyAdminOrOwner(Long companyId) {
        return hasCompanyRole(companyId, "COMPANY_OWNER", "OWNER", "COMPANY_ADMIN", "ADMIN");
    }

    @Transactional(readOnly = true)
    public boolean canManageMembers(Long companyId) {
        return isCompanyAdminOrOwner(companyId);
    }

    @Transactional(readOnly = true)
    public boolean canAccessMemberWorkProfile(Long companyId, Long memberId) {
        if (companyId == null || memberId == null) return false;
        try {
            User user = resolveCurrentUser();
            if (!user.isEnabled()) return false;
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) return true;

            Optional<CompanyMember> viewerMembership = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
            if (viewerMembership.isEmpty()) return false;

            Optional<CompanyMember> target = companyMemberRepository.findById(memberId);
            return target.isPresent() && target.get().getCompany().getId().equals(companyId);
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public boolean canModifyMemberWorkProfile(Long companyId, Long memberId) {
        if (companyId == null || memberId == null) return false;
        try {
            User user = resolveCurrentUser();
            if (!user.isEnabled()) return false;
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) return true;

            Optional<CompanyMember> viewerMembership = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
            if (viewerMembership.isEmpty()) return false;

            CompanyMember viewer = viewerMembership.get();
            Optional<CompanyMember> targetOpt = companyMemberRepository.findById(memberId);
            if (targetOpt.isEmpty() || !targetOpt.get().getCompany().getId().equals(companyId)) return false;

            CompanyMember target = targetOpt.get();
            // Self modification of personal work details
            if (viewer.getId().equals(target.getId())) {
                return true;
            }

            // Company Owner modifying other members
            if (viewer.getRole() == CompanyRole.COMPANY_OWNER) {
                return true;
            }

            // Company Admin modifying other members (except Owner)
            if (viewer.getRole() == CompanyRole.COMPANY_ADMIN) {
                return target.getRole() != CompanyRole.COMPANY_OWNER;
            }

            return false;
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public void enforceMembership(Long companyId) {
        if (!hasActiveMembership(companyId)) {
            throw new AccessDeniedException("Access denied: You are not an active member of company ID " + companyId);
        }
    }

    @Transactional(readOnly = true)
    public void enforceCompanyRole(Long companyId, CompanyRole... roles) {
        if (roles == null || roles.length == 0) {
            enforceMembership(companyId);
            return;
        }
        String[] roleNames = Arrays.stream(roles).map(CompanyRole::name).toArray(String[]::new);
        if (!hasCompanyRole(companyId, roleNames)) {
            throw new AccessDeniedException("Access denied: Your company role does not have permission for this operation in company ID " + companyId);
        }
    }

    @Transactional(readOnly = true)
    public void enforceCompanyAdminOrOwner(Long companyId) {
        if (!isCompanyAdminOrOwner(companyId)) {
            throw new AccessDeniedException("Access denied: Administrative privileges required in company ID " + companyId);
        }
    }

    public void enforceNotSelf(Long actorMemberId, Long targetMemberId, String operation) {
        if (actorMemberId != null && actorMemberId.equals(targetMemberId)) {
            throw new AccessDeniedException("Access denied: You cannot perform " + operation + " on yourself");
        }
    }
}
