package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyOwnershipTransfer;
import com.hyrrapp.modules.company.entity.OwnershipTransferStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOwnershipTransferRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CompanyOwnershipTransferAuthorizationTest {

    private CompanyOwnershipTransferRepository transferRepository;
    private CompanyMemberRepository memberRepository;
    private CompanyRepository companyRepository;
    private CompanyOwnershipTransferService service;
    private User currentOwner;

    @BeforeEach
    void setUp() {
        transferRepository = mock(CompanyOwnershipTransferRepository.class);
        memberRepository = mock(CompanyMemberRepository.class);
        companyRepository = mock(CompanyRepository.class);
        service = new CompanyOwnershipTransferService(
                transferRepository, memberRepository, companyRepository,
                mock(EmailCommunicationService.class),
                mock(SuperAdminAuditLogService.class));
        currentOwner = User.builder().id(1L).name("Current Owner")
                .email("owner@example.test").role(Role.COMPANY_OWNER).active(true).build();
    }

    @Test
    void suspendedProposedMemberCannotReceiveOwnership() {
        Company company = Company.builder().id(5L).name("Acme").status("ACTIVE").build();
        CompanyMember ownerMembership = CompanyMember.builder().user(currentOwner)
                .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        User proposed = User.builder().id(2L).name("Proposed")
                .email("proposed@example.test").role(Role.RECRUITER).active(true).build();
        CompanyMember targetMembership = CompanyMember.builder().user(proposed)
                .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.SUSPENDED).build();
        when(companyRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(company));
        when(memberRepository.findByCompanyIdAndUserId(5L, 1L)).thenReturn(Optional.of(ownerMembership));
        when(memberRepository.findByCompanyIdAndUserId(5L, 2L)).thenReturn(Optional.of(targetMembership));

        assertThrows(BadRequestException.class, () -> service.initiateTransfer(5L, 2L, currentOwner));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void inactiveCurrentOwnerCannotInitiateTransfer() {
        currentOwner.setActive(false);

        assertThrows(com.hyrrapp.common.exception.UnauthorizedException.class,
                () -> service.initiateTransfer(5L, 2L, currentOwner));
        verify(memberRepository, never()).findByCompanyIdAndUserId(anyLong(), anyLong());
    }

    @Test
    void acceptanceRevalidatesMembershipsAndChangesOnlyCompanyRoles() {
        Company company = Company.builder().id(5L).name("Acme").status("ACTIVE").build();
        User proposed = User.builder().id(2L).name("New Owner")
                .email("new-owner@example.test").role(Role.RECRUITER).active(true).build();
        CompanyMember oldMembership = CompanyMember.builder().user(currentOwner)
                .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        CompanyMember newMembership = CompanyMember.builder().user(proposed)
                .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build();
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .company(company).currentOwner(currentOwner).proposedOwner(proposed)
                .token("one-time-token").status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(1)).build();
        when(transferRepository.findByToken("one-time-token")).thenReturn(Optional.of(transfer));
        when(transferRepository.findByTokenForUpdate("one-time-token")).thenReturn(Optional.of(transfer));
        when(companyRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(company));
        when(memberRepository.findByCompanyIdAndUserId(5L, 1L)).thenReturn(Optional.of(oldMembership));
        when(memberRepository.findByCompanyIdAndUserId(5L, 2L)).thenReturn(Optional.of(newMembership));
        when(transferRepository.save(any(CompanyOwnershipTransfer.class))).thenAnswer(call -> call.getArgument(0));

        service.acceptTransfer("one-time-token", proposed);

        org.junit.jupiter.api.Assertions.assertEquals(CompanyRole.COMPANY_ADMIN, oldMembership.getRole());
        org.junit.jupiter.api.Assertions.assertEquals(CompanyRole.COMPANY_OWNER, newMembership.getRole());
        org.junit.jupiter.api.Assertions.assertEquals(Role.RECRUITER, proposed.getRole());
        org.junit.jupiter.api.Assertions.assertEquals(OwnershipTransferStatus.ACCEPTED, transfer.getStatus());
    }
}
