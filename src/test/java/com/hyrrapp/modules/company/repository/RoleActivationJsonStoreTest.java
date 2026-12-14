package com.hyrrapp.modules.company.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.ActivationStatus;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.RoleActivationProfile;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleActivationJsonStoreTest {
    @Mock private CompanyMemberRepository members;
    @Mock private CompanyInvitationRepository invitations;

    @Test
    void createsPendingMemberWithoutGrantingTenantRole() {
        User user = User.builder().id(2L).email("recruiter@example.com").build();
        Company company = Company.builder().id(3L).name("Acme").build();
        CompanyInvitation invitation = CompanyInvitation.builder().id(4L).company(company)
                .role(CompanyRole.RECRUITER).build();
        when(members.findByCompanyIdAndUserId(3L, 2L)).thenReturn(Optional.empty());
        when(members.save(any(CompanyMember.class))).thenAnswer(call -> {
            CompanyMember member = call.getArgument(0);
            if (member.getId() == null) member.setId(5L);
            return member;
        });
        RoleActivationJsonStore store = new RoleActivationJsonStore(members, invitations,
                new UserJsonDocumentMapper(new ObjectMapper().findAndRegisterModules()));

        RoleActivationProfile profile = store.save(RoleActivationProfile.builder().user(user).company(company)
                .invitation(invitation).targetRole(CompanyRole.RECRUITER)
                .status(ActivationStatus.IN_PROGRESS).build());

        assertThat(profile.getId()).isEqualTo(5L);
        assertThat(profile.getStatus()).isEqualTo(ActivationStatus.IN_PROGRESS);
        org.mockito.ArgumentCaptor<CompanyMember> captured = org.mockito.ArgumentCaptor.forClass(CompanyMember.class);
        org.mockito.Mockito.verify(members, org.mockito.Mockito.atLeastOnce()).save(captured.capture());
        assertThat(captured.getAllValues().get(0).getStatus()).isEqualTo(CompanyMemberStatus.PENDING);
        assertThat(captured.getAllValues().get(captured.getAllValues().size() - 1).getActivationData())
                .containsEntry("invitationId", 4L);
    }
}
