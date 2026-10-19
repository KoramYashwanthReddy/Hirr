package com.hyrrapp.modules.user.security;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Centralized Enterprise Authorization Evaluator for Personal Profiles and Documents.
 * Enforces ownership, profile visibility policies, privacy filtering integration,
 * and authorized recruiter resume access.
 */
@Slf4j
@Service("profileSecurity")
@RequiredArgsConstructor
public class ProfileSecurityEvaluator {

    private final UserRepository userRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ProfilePrivacyService profilePrivacyService;

    public User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user credentials are no longer valid"));
    }

    public UserPrincipal resolveCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        try {
            User user = resolveCurrentUser();
            return UserPrincipal.create(user);
        } catch (Exception e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public boolean isSelf(Long targetUserId) {
        if (targetUserId == null) return false;
        try {
            User current = resolveCurrentUser();
            return current.getId().equals(targetUserId);
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public boolean isSelfOrAdmin(Long targetUserId) {
        if (targetUserId == null) return false;
        try {
            User current = resolveCurrentUser();
            if (current.getRole() == Role.ADMIN || current.getRole() == Role.SUPER_ADMIN) return true;
            return current.getId().equals(targetUserId);
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public boolean canViewProfile(Long targetUserId) {
        if (targetUserId == null) return false;
        try {
            User target = userRepository.findById(targetUserId).orElse(null);
            if (target == null) return false;
            UserPrincipal viewer = resolveCurrentPrincipal();
            if (profilePrivacyService != null) {
                return profilePrivacyService.canViewProfile(target, viewer);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public boolean canDownloadDocument(Long documentId) {
        if (documentId == null) return false;
        try {
            User current = resolveCurrentUser();
            UserDocument doc = userDocumentRepository.findById(documentId).orElse(null);
            if (doc == null) return false;

            // 1. Owner
            if (doc.getUser().getId().equals(current.getId())) {
                return true;
            }

            // 2. Platform Admin
            if (current.getRole() == Role.ADMIN || current.getRole() == Role.SUPER_ADMIN) {
                return true;
            }

            // 3. Recruiter/Hiring Role in an active, verified company
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(current.getId());
            boolean isCompanyRecruitingRole = memberships.stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .anyMatch(m -> m.getRole() == CompanyRole.RECRUITER
                            || m.getRole() == CompanyRole.COMPANY_ADMIN
                            || m.getRole() == CompanyRole.COMPANY_OWNER
                            || m.getRole() == CompanyRole.HIRING_MANAGER);

            boolean isGlobalRecruiter = current.getRole() == Role.RECRUITER
                    || current.getRole() == Role.COMPANY_ADMIN
                    || current.getRole() == Role.COMPANY_OWNER;

            if (isCompanyRecruitingRole || isGlobalRecruiter) {
                if (profilePrivacyService != null) {
                    return profilePrivacyService.getOrCreatePrivacy(doc.getUser()).isShowResumes();
                }
                return false;
            }

            return false;
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public void enforceOwner(Long targetUserId) {
        if (!isSelf(targetUserId)) {
            throw new AccessDeniedException("Access denied: You do not own this profile resource");
        }
    }

    @Transactional(readOnly = true)
    public void enforceOwnerOrAdmin(Long targetUserId) {
        if (!isSelfOrAdmin(targetUserId)) {
            throw new AccessDeniedException("Access denied: You do not have permission to access or modify this profile");
        }
    }

    @Transactional(readOnly = true)
    public void enforceDocumentAccess(Long documentId) {
        if (!canDownloadDocument(documentId)) {
            throw new AccessDeniedException("Access denied: You do not have permission to access or download this document");
        }
    }
}
