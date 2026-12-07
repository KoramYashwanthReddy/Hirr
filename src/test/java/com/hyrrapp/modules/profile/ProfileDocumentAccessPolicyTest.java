package com.hyrrapp.modules.profile;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProfileDocumentAccessPolicyTest {

    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final ApplicationRecruiterAuthorization recruitment = mock(ApplicationRecruiterAuthorization.class);
    private final ProfilePrivacyService privacy = mock(ProfilePrivacyService.class);
    private final ProfileDocumentAccessPolicy policy = new ProfileDocumentAccessPolicy(applications, recruitment, privacy);
    private User owner;
    private User recruiter;
    private UserDocument resume;
    private JobApplication application;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(10L).email("owner@example.com").role(Role.USER).enabled(true).build();
        recruiter = User.builder().id(20L).email("recruiter@example.com").role(Role.RECRUITER).enabled(true).build();
        resume = UserDocument.builder().id(30L).user(owner).category("RESUME").active(true).build();
        application = JobApplication.builder().id(40L).user(owner).companyId(50L).resumeDocumentId(30L).build();
        when(privacy.getOrCreatePrivacy(owner)).thenReturn(UserProfilePrivacy.builder().showResumes(true).build());
        when(applications.findByUserIdAndResumeDocumentId(10L, 30L)).thenReturn(List.of(application));
        when(recruitment.resolveCompanyId(application)).thenReturn(50L);
    }

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void ownerAndPlatformAdminCanAccessOwnAndAdministrativeDocuments() {
        assertDoesNotThrow(() -> policy.enforceAccess(owner, resume));
        User admin = User.builder().id(21L).email("admin@example.com").role(Role.ADMIN).enabled(true).build();
        assertDoesNotThrow(() -> policy.enforceAccess(admin, resume));
        verifyNoInteractions(applications, recruitment, privacy);
    }

    @Test
    void verifiedApplicationForExactResumeAllowsRecruiter() {
        assertDoesNotThrow(() -> policy.enforceAccess(recruiter, resume));
        verify(recruitment).authorizeApplication(application, recruiter.getEmail(), "profile-resume-download");
    }

    @Test
    void noReferencedApplicationDeniesGlobalRecruiterRole() {
        when(applications.findByUserIdAndResumeDocumentId(10L, 30L)).thenReturn(List.of());
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
        verifyNoInteractions(recruitment);
    }

    @Test
    void withdrawnApplicationCannotGrantAccess() {
        application.setStatus(ApplicationStatus.WITHDRAWN);
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
        verify(recruitment, never()).authorizeApplication(any(), anyString(), anyString());
    }

    @Test
    void recruiterAssignmentOrCompanyFailureDenies() {
        doThrow(new AccessDeniedException("outside assignment"))
                .when(recruitment).authorizeApplication(any(), anyString(), anyString());
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
    }

    @Test
    void hiddenInactiveAndNonResumeDocumentsDeny() {
        when(privacy.getOrCreatePrivacy(owner)).thenReturn(UserProfilePrivacy.builder().showResumes(false).build());
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
        when(privacy.getOrCreatePrivacy(owner)).thenReturn(UserProfilePrivacy.builder().showResumes(true).build());
        resume.setActive(false);
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
        resume.setActive(true);
        resume.setCategory("CERTIFICATE");
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
        verifyNoInteractions(recruitment);
    }

    @Test
    void selectedTenantCannotReadAnotherCompanyApplication() {
        TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(99L).build());
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(recruiter, resume));
        verify(recruitment, never()).authorizeApplication(any(), anyString(), anyString());
    }

    @Test
    void disabledActorCannotReadEvenOwnDocument() {
        owner.setEnabled(false);
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(owner, resume));
    }

    @Test
    void quarantinedDocumentCannotBeReadEvenByOwner() {
        resume.setScanStatus("QUARANTINED");
        assertThrows(AccessDeniedException.class, () -> policy.enforceAccess(owner, resume));
    }
}
