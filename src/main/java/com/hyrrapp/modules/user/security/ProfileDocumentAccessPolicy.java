package com.hyrrapp.modules.user.security;

import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/** Authoritative access decision for profile document metadata and bytes. */
@Component
@RequiredArgsConstructor
public class ProfileDocumentAccessPolicy {

    private final JobApplicationRepository applicationRepository;
    private final ApplicationRecruiterAuthorization applicationAuthorization;
    private final ProfilePrivacyService privacyService;

    @Transactional(readOnly = true)
    public void enforceAccess(User actor, UserDocument document) {
        if (actor == null || document == null || document.getUser() == null || !actor.isEnabled()) {
            throw denied();
        }
        if ("INFECTED".equalsIgnoreCase(document.getScanStatus())
                || "QUARANTINED".equalsIgnoreCase(document.getScanStatus())
                || "SCAN_FAILED".equalsIgnoreCase(document.getScanStatus())) {
            throw denied();
        }
        if (Objects.equals(actor.getId(), document.getUserId())) {
            return;
        }
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (!Boolean.TRUE.equals(document.getActive()) || !"RESUME".equalsIgnoreCase(document.getCategory())) {
            throw denied();
        }
        var privacy = privacyService.getOrCreatePrivacy(document.getUser());
        if (privacy == null || !privacy.isShowResumes()) {
            throw denied();
        }

        Long tenantId = TenantContextHolder.getTenantId();
        boolean authorized = applicationRepository
                .findByUserIdAndResumeDocumentId(document.getUserId(), document.getId())
                .stream()
                .filter(application -> Objects.equals(application.getUserId(), document.getUserId())
                        && Objects.equals(application.getResumeDocumentId(), document.getId()))
                .filter(application -> application.getStatus() != ApplicationStatus.WITHDRAWN)
                .anyMatch(application -> {
                    try {
                        Long companyId = applicationAuthorization.resolveCompanyId(application);
                        if (tenantId != null && !Objects.equals(tenantId, companyId)) {
                            return false;
                        }
                        applicationAuthorization.authorizeApplication(application, actor.getEmail(), "profile-resume-download");
                        return true;
                    } catch (AccessDeniedException | com.hyrrapp.common.exception.UnauthorizedException
                             | com.hyrrapp.common.exception.BadRequestException
                             | com.hyrrapp.common.exception.ResourceNotFoundException denied) {
                        return false;
                    }
                });
        if (!authorized) {
            throw denied();
        }
    }

    private AccessDeniedException denied() {
        return new AccessDeniedException("You do not have permission to access this document");
    }
}
