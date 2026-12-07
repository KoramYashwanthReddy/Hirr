package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.dto.CreateAdminRequest;
import com.hyrrapp.modules.superadmin.dto.SuperAdminDashboardResponse;
import com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse;
import com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest;
import com.hyrrapp.modules.superadmin.service.impl.SuperAdminServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SuperAdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private AuthService authService;

    @Mock
    private com.hyrrapp.modules.auth.service.RefreshTokenService refreshTokenService;

    @InjectMocks
    private SuperAdminServiceImpl superAdminService;

    private User superAdminUser;
    private User adminUser;
    private User regularUser;

    @BeforeEach
    void setUp() {
        superAdminUser = User.builder()
                .id(1L)
                .name("Super Admin")
                .email("superadmin@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

        adminUser = User.builder()
                .id(2L)
                .name("Admin User")
                .email("admin@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.ADMIN)
                .active(true)
                .build();

        regularUser = User.builder()
                .id(3L)
                .name("Regular User")
                .email("user@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("getDashboardMetrics should calculate correct counts from UserRepository")
    void getDashboardMetrics_ShouldReturnMetrics() {
        when(userRepository.countByDeletedFalse()).thenReturn(100L);
        when(userRepository.countByDeletedFalseAndActiveTrue()).thenReturn(90L);
        when(userRepository.countByDeletedFalseAndActiveFalse()).thenReturn(10L);
        when(userRepository.countByDeletedTrue()).thenReturn(0L);
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(5L);
        when(userRepository.countByRoleAndActive(Role.ADMIN, true)).thenReturn(4L);
        when(userRepository.countByRole(Role.SUPER_ADMIN)).thenReturn(1L);

        SuperAdminDashboardResponse response = superAdminService.getDashboardMetrics();

        assertEquals(100L, response.getTotalUsers());
        assertEquals(90L, response.getActiveUsers());
        assertEquals(10L, response.getSuspendedUsers());
        assertEquals(5L, response.getTotalAdmins());
        assertEquals(4L, response.getActiveAdmins());
        assertEquals(1L, response.getTotalSuperAdmins());
    }

    @Test
    @DisplayName("createAdmin rejects direct privileged account provisioning")
    void createAdmin_RequiresGovernedAssignment() {
        CreateAdminRequest request = CreateAdminRequest.builder()
                .name("New Admin")
                .email("newadmin@hyrrapp.com")
                .password("Password123!")
                .build();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> superAdminService.createAdmin(request, "superadmin@hyrrapp.com"));
        verifyNoInteractions(userRepository, auditLogService, emailCommunicationService, authService);
    }

    @Test
    @DisplayName("createAdmin fails closed before looking up account details")
    void createAdmin_FailsClosedBeforeLookup() {
        CreateAdminRequest request = CreateAdminRequest.builder()
                .name("Existing Admin")
                .email("admin@hyrrapp.com")
                .password("Password123!")
                .build();

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                superAdminService.createAdmin(request, "superadmin@hyrrapp.com"));
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("updateAdminStatus should disable admin account")
    void updateAdminStatus_DisableAdmin() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(adminUser));
        when(userRepository.findByEmail("superadmin@hyrrapp.com")).thenReturn(Optional.of(superAdminUser));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        UpdateStatusRequest request = new UpdateStatusRequest(false);
        SuperAdminUserResponse response = superAdminService.updateAdminStatus(2L, request, "superadmin@hyrrapp.com");

        assertFalse(response.isActive());
        verify(auditLogService).logAction(eq(1L), eq("superadmin@hyrrapp.com"), eq(2L), eq("admin@hyrrapp.com"), eq("ADMIN_DISABLED"), anyString());
    }

    @Test
    @DisplayName("updateUserStatus disabling last SUPER_ADMIN should throw BadRequestException")
    void updateUserStatus_DisablingLastSuperAdmin_ShouldThrowException() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(superAdminUser));
        when(userRepository.countByRoleAndActive(Role.SUPER_ADMIN, true)).thenReturn(1L);

        UpdateStatusRequest request = new UpdateStatusRequest(false);
        assertThrows(BadRequestException.class, () ->
                superAdminService.updateUserStatus(1L, request, "superadmin@hyrrapp.com"));

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("removeAdminRole rejects direct demotion")
    void removeAdminRole_RequiresGovernedAssignment() {
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                superAdminService.removeAdminRole(1L, "superadmin@hyrrapp.com"));
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("updateUser rejects a role change before saving")
    void updateUser_RejectsDirectRoleChange() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(regularUser));
        com.hyrrapp.modules.superadmin.dto.UpdateUserRequest request =
                com.hyrrapp.modules.superadmin.dto.UpdateUserRequest.builder()
                        .name("Regular User").email("user@hyrrapp.com")
                        .role(Role.ADMIN).active(true).build();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> superAdminService.updateUser(3L, request, "superadmin@hyrrapp.com"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("createUser rejects a privileged role before saving")
    void createUser_RejectsDirectPrivilegedRole() {
        com.hyrrapp.modules.superadmin.dto.CreateUserRequest request =
                com.hyrrapp.modules.superadmin.dto.CreateUserRequest.builder()
                        .name("New Admin").email("newadmin@hyrrapp.com")
                        .role(Role.ADMIN).active(true).build();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> superAdminService.createUser(request, "superadmin@hyrrapp.com"));
        verify(userRepository, never()).save(any(User.class));
    }
}
