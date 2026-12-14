package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.iam.dto.PrivilegedRoleAssignmentRequest;
import com.hyrrapp.common.iam.service.AdvancedIdentitySecurityService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.AdminRoleChangeRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminRoleChangeControllerTest {
    @Mock private UserRepository users;
    @Mock private AdvancedIdentitySecurityService iamSecurityService;
    @Mock private UserPrincipal actor;
    @InjectMocks private AdminUserController controller;

    @Test
    void approvedChangeUsesGovernedServiceAndReturnsPersistedRole() {
        User before = User.builder().id(23L).email("target@example.test").role(Role.USER).active(true).build();
        User after = User.builder().id(23L).email("target@example.test").role(Role.ADMIN).active(true).build();
        when(users.findById(23L)).thenReturn(Optional.of(before), Optional.of(after));

        var response = controller.updateUserRole(23L,
                new AdminRoleChangeRequest("ADMIN", "REQ-123", "STEP-123", "Approved access"), actor);

        ArgumentCaptor<PrivilegedRoleAssignmentRequest> request = ArgumentCaptor.forClass(PrivilegedRoleAssignmentRequest.class);
        verify(iamSecurityService).assignPrivilegedRole(request.capture(), same(actor));
        assertEquals(23L, request.getValue().getTargetUserId());
        assertEquals("target@example.test", request.getValue().getTargetUserEmail());
        assertEquals("ADMIN", request.getValue().getNewRole());
        assertEquals("REQ-123", request.getValue().getApprovedRequestId());
        assertEquals("STEP-123", request.getValue().getStepUpAuthToken());
        assertEquals("Approved access", request.getValue().getReason());
        assertEquals(Role.ADMIN, response.getBody().getData().getRole());
    }

    @Test
    void deniedGovernanceNeverReturnsAChangedRole() {
        User before = User.builder().id(23L).email("target@example.test").role(Role.USER).active(true).build();
        when(users.findById(23L)).thenReturn(Optional.of(before));
        doThrow(new AccessDeniedException("Approval is required"))
                .when(iamSecurityService).assignPrivilegedRole(any(), same(actor));

        assertThrows(AccessDeniedException.class, () -> controller.updateUserRole(23L,
                new AdminRoleChangeRequest("ADMIN", "INVALID", "INVALID", "test"), actor));
        verify(users, times(1)).findById(23L);
    }
}
