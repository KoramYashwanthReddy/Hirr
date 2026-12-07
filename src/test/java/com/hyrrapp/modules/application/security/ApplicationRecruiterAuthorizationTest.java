package com.hyrrapp.modules.application.security;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ApplicationRecruiterAuthorizationTest {
    private final JobPostingRepository jobs = mock(JobPostingRepository.class);
    private final CompanyAccessPolicyService policy = mock(CompanyAccessPolicyService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CompanyMemberRepository members = mock(CompanyMemberRepository.class);
    private final ApplicationRecruiterAuthorization guard =
            new ApplicationRecruiterAuthorization(jobs, policy, users, members);

    @Test
    void recruiterCanOnlyAccessAssignedApplication() {
        User actor = mock(User.class);
        when(actor.getId()).thenReturn(7L);
        when(users.findByEmail("recruiter@example.test")).thenReturn(Optional.of(actor));
        CompanyMember membership = mock(CompanyMember.class);
        when(membership.getStatus()).thenReturn(CompanyMemberStatus.ACTIVE);
        when(membership.getRole()).thenReturn(CompanyRole.RECRUITER);
        when(members.findByCompanyIdAndUserId(3L, 7L)).thenReturn(Optional.of(membership));

        JobApplication application = mock(JobApplication.class);
        when(application.getCompanyId()).thenReturn(3L);
        when(application.getJobId()).thenReturn(null);
        when(application.getAssignedRecruiterId()).thenReturn(8L);
        assertThatThrownBy(() -> guard.authorizeApplication(application, "recruiter@example.test", "VIEW_APPLICATIONS"))
                .isInstanceOf(AccessDeniedException.class);

        when(application.getAssignedRecruiterId()).thenReturn(7L);
        assertThat(guard.authorizeApplication(application, "recruiter@example.test", "VIEW_APPLICATIONS"))
                .isEqualTo(3L);
        verify(policy, times(2)).enforceRecruitmentAccess(3L, "recruiter@example.test", "VIEW_APPLICATIONS");
    }

    @Test
    void revokedMembershipCannotUseAssignment() {
        User actor = mock(User.class);
        when(actor.getId()).thenReturn(7L);
        when(users.findByEmail("recruiter@example.test")).thenReturn(Optional.of(actor));
        CompanyMember membership = mock(CompanyMember.class);
        when(membership.getStatus()).thenReturn(CompanyMemberStatus.REMOVED);
        when(members.findByCompanyIdAndUserId(3L, 7L)).thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> guard.assignedRecruiterScope(3L, "recruiter@example.test"))
                .isInstanceOf(AccessDeniedException.class);
    }
}
