package com.hyrrapp.modules.recommendation.security;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/**
 * Centralized security validator enforcing administrative feed exclusion,
 * role-based category permissions, and tenant organization isolation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecommendationSecurityValidator {

    private final CompanyMemberRepository companyMemberRepository;

    private static final Set<Role> TALENT_ACQUISITION_ROLES = Set.of(
            Role.RECRUITER,
            Role.HIRING_MANAGER,
            Role.COMPANY_ADMIN,
            Role.COMPANY_OWNER
    );

    /**
     * Strictly verifies that the authenticated caller is NOT an ADMIN or SUPER_ADMIN.
     * Administrative accounts are barred from personalized recommendation feeds.
     */
    public void assertUserNotAdmin(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access recommendation feeds");
        }
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            log.warn("Security violation: Administrative user #{} attempted to access recommendation feeds", principal.getId());
            throw new AccessDeniedException("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded from recommendation interaction feeds");
        }
    }

    /**
     * Enforces category-specific role permissions.
     */
    public void assertCategoryPermittedForRole(RecommendationCategory category, UserPrincipal principal) {
        assertUserNotAdmin(principal);

        if (category == null) {
            throw new IllegalArgumentException("Recommendation category cannot be null");
        }

        Role userRole = principal.getRole();

        switch (category) {
            case CANDIDATES:
            case HIRING_ACTIONS:
                if (!isTalentAcquisitionAuthorized(principal)) {
                    log.warn("Access denied: User #{} with role {} attempted to access recruiter category {}",
                            principal.getId(), userRole, category);
                    throw new AccessDeniedException("Access to candidate and hiring action recommendations is restricted to authorized company recruiters and hiring managers");
                }
                break;

            case JOBS:
            case SIMILAR_JOBS:
            case SKILLS:
            case CAREER_GROWTH:
                // Permitted for job seekers and non-admin members
                break;

            case PEOPLE:
            case COMPANIES:
            case INTERVIEW_PREPARATION:
                // Permitted for all verified users (except ADMIN/SUPER_ADMIN checked above)
                break;

            default:
                break;
        }
    }

    /**
     * Verifies that the authenticated principal is an active member or owner of the given company.
     */
    public void assertCompanyTenantAccess(UserPrincipal principal, Long companyId) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access tenant recommendation configuration");
        }
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID cannot be null");
        }

        // SUPER_ADMIN has platform oversight for tenant administration
        if (principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        Optional<CompanyMember> membership = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
        if (membership.isEmpty() || membership.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            log.warn("Tenant access denied: User #{} is not an active member of company #{}", principal.getId(), companyId);
            throw new AccessDeniedException("You do not have access to manage recommendation settings for this organization");
        }

        com.hyrrapp.modules.company.entity.CompanyRole memberRole = membership.get().getRole();
        if (memberRole != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER && 
            memberRole != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN) {
            log.warn("Tenant access denied: User #{} has insufficient role {} in company #{}", principal.getId(), memberRole, companyId);
            throw new AccessDeniedException("Only Company Owners and Company Admins can manage company recommendation settings");
        }
    }

    /**
     * Verifies that the authenticated principal is an active recruiter, hiring manager, company admin,
     * or company owner permitted to discover candidates and manage requisitions for the given company.
     */
    public void assertCompanyRecruiterAccess(UserPrincipal principal, Long companyId) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access company candidate discovery");
        }
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID cannot be null");
        }

        // SUPER_ADMIN has platform oversight
        if (principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        Optional<CompanyMember> membership = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
        if (membership.isEmpty() || membership.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            log.warn("Candidate discovery access denied: User #{} is not an active member of company #{}", principal.getId(), companyId);
            throw new AccessDeniedException("You do not have access to candidate discovery for this organization");
        }

        com.hyrrapp.modules.company.entity.CompanyRole memberRole = membership.get().getRole();
        if (memberRole != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER &&
            memberRole != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN &&
            memberRole != com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER &&
            memberRole != com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER) {
            log.warn("Candidate discovery access denied: User #{} has insufficient role {} in company #{}", principal.getId(), memberRole, companyId);
            throw new AccessDeniedException("Only Recruiters, Hiring Managers, and Company Admins can discover candidates for this organization");
        }
    }

    /**
     * Safe non-throwing check whether a category is permitted for the given principal.
     */
    public boolean isCategoryPermittedForUser(RecommendationCategory category, UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return false;
        }
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return false;
        }
        if (category == RecommendationCategory.CANDIDATES || category == RecommendationCategory.HIRING_ACTIONS) {
            return isTalentAcquisitionAuthorized(principal);
        }
        return true;
    }

    private boolean isTalentAcquisitionAuthorized(UserPrincipal principal) {
        if (TALENT_ACQUISITION_ROLES.contains(principal.getRole())) {
            return true;
        }
        // Check authorities for company roles
        return principal.getAuthorities().stream().anyMatch(auth ->
                auth.getAuthority().equals("ROLE_RECRUITER") ||
                auth.getAuthority().equals("ROLE_HIRING_MANAGER") ||
                auth.getAuthority().equals("ROLE_COMPANY_ADMIN") ||
                auth.getAuthority().equals("ROLE_COMPANY_OWNER")
        );
    }
}
