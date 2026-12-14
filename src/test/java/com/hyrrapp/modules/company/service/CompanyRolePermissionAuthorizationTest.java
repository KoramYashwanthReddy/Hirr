package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyRolePermissionRepository;
import com.hyrrapp.modules.company.service.impl.CompanyRolePermissionServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CompanyRolePermissionAuthorizationTest {

    private CompanyMemberRepository memberRepository;
    private CompanyRepository companyRepository;
    private CompanyRolePermissionServiceImpl service;
    private User actor;

    @BeforeEach
    void setUp() {
        memberRepository = mock(CompanyMemberRepository.class);
        companyRepository = mock(CompanyRepository.class);
        service = new CompanyRolePermissionServiceImpl(
                mock(CompanyRolePermissionRepository.class), memberRepository,
                companyRepository, mock(CompanyActivityLogService.class));
        actor = User.builder().id(10L).email("member@example.test").role(Role.RECRUITER).active(true).build();
    }

    @Test
    void inactiveMembershipCannotReadCompanyRoleSettings() {
        CompanyMember member = CompanyMember.builder()
                .user(actor).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.SUSPENDED).build();
        when(memberRepository.findByUserIdAndCompanyId(10L, 20L)).thenReturn(Optional.of(member));

        assertThrows(AccessDeniedException.class,
                () -> service.getRoleConfig(20L, CompanyRole.RECRUITER, actor));
        verify(memberRepository, never()).save(any());
    }

    @Test
    void absentMembershipCannotBeSilentlyPromotedToOwner() {
        when(memberRepository.findByUserIdAndCompanyId(10L, 20L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> service.getRoleConfig(20L, CompanyRole.RECRUITER, actor));
        verify(memberRepository, never()).save(any());
    }

    @Test
    void platformRoleWithoutCompanyMembershipCannotConfigureAnotherCompany() {
        actor.setRole(Role.SUPER_ADMIN);
        when(memberRepository.findByUserIdAndCompanyId(10L, 20L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> service.updateRoleConfig(20L, CompanyRole.RECRUITER,
                        com.hyrrapp.modules.company.dto.UpdateRolePermissionsRequest.builder()
                                .role(CompanyRole.RECRUITER).permissions(List.of("CANDIDATE_PIPELINE")).build(), actor));
    }

    @Test
    void companyAdminCannotExpandRecruiterPermissionBoundary() {
        actor.setRole(Role.COMPANY_ADMIN);
        CompanyMember adminMembership = CompanyMember.builder()
                .user(actor).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build();
        when(memberRepository.findByUserIdAndCompanyId(10L, 20L)).thenReturn(Optional.of(adminMembership));
        when(companyRepository.findById(20L)).thenReturn(Optional.of(
                com.hyrrapp.modules.superadmin.entity.Company.builder().id(20L).name("Acme").build()));

        assertThrows(AccessDeniedException.class,
                () -> service.updateRoleConfig(20L, CompanyRole.RECRUITER,
                        com.hyrrapp.modules.company.dto.UpdateRolePermissionsRequest.builder()
                                .role(CompanyRole.RECRUITER).permissions(List.of("BILLING_CONTROL")).build(), actor));
    }
}
