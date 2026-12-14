package com.hyrrapp.modules.user.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.UpdateUserRequest;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.hyrrapp.modules.user.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private jakarta.persistence.EntityManager entityManager;

    @InjectMocks
    private UserServiceImpl userService;

    private User sampleUser;
    private User sampleAdmin;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Jane Doe")
                .firstName("Jane")
                .lastName("Doe")
                .email("jane.doe@example.com")
                .password("encoded_pass_123")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        sampleAdmin = User.builder()
                .id(2L)
                .name("Admin User")
                .firstName("Admin")
                .lastName("User")
                .email("admin@example.com")
                .password("encoded_admin_pass")
                .role(Role.ADMIN)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should retrieve current user profile successfully")
    void testGetCurrentUserProfileSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        UserResponse response = userService.getCurrentUserProfile("jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("Jane Doe");
        assertThat(response.getEmail()).isEqualTo("jane.doe@example.com");
        assertThat(response.getActive()).isTrue();
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user profile not found")
    void testGetCurrentUserProfileNotFound() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getCurrentUserProfile("unknown@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should update user profile name and email successfully")
    void testUpdateCurrentUserProfileSuccess() {
        UpdateUserRequest request = UpdateUserRequest.builder()
                .name("Jane Smith")
                .email("jane.smith@example.com")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.existsByEmail("jane.smith@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.updateCurrentUserProfile("jane.doe@example.com", request);

        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("Jane Smith");
        assertThat(response.getEmail()).isEqualTo("jane.smith@example.com");
        verify(userRepository).save(sampleUser);
    }

    @Test
    @DisplayName("Should update only name when email remains unchanged")
    void testUpdateCurrentUserProfileSameEmail() {
        UpdateUserRequest request = UpdateUserRequest.builder()
                .name("Jane Updated")
                .email("jane.doe@example.com")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.updateCurrentUserProfile("jane.doe@example.com", request);

        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("Jane Updated");
        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository).save(sampleUser);
    }

    @Test
    @DisplayName("Should reject email update if new email is already in use")
    void testUpdateCurrentUserProfileDuplicateEmail() {
        UpdateUserRequest request = UpdateUserRequest.builder()
                .name("Jane Smith")
                .email("existing@example.com")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateCurrentUserProfile("jane.doe@example.com", request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should change password successfully when current password is correct")
    void testChangePasswordSuccess() {
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("OldPassword123")
                .newPassword("NewPassword456")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("OldPassword123", "encoded_pass_123")).thenReturn(true);
        when(passwordEncoder.matches("NewPassword456", "encoded_pass_123")).thenReturn(false);
        when(passwordEncoder.encode("NewPassword456")).thenReturn("new_encoded_pass");

        userService.changePassword("jane.doe@example.com", request);

        verify(passwordEncoder).encode("NewPassword456");
        verify(userRepository).save(sampleUser);
        assertThat(sampleUser.getPassword()).isEqualTo("new_encoded_pass");
    }

    @Test
    @DisplayName("Should throw BadRequestException if current password is incorrect")
    void testChangePasswordIncorrectCurrentPassword() {
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("WrongPassword")
                .newPassword("NewPassword456")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("WrongPassword", "encoded_pass_123")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword("jane.doe@example.com", request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid current password");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw BadRequestException if new password matches current password")
    void testChangePasswordSameAsCurrentPassword() {
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("OldPassword123")
                .newPassword("OldPassword123")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("OldPassword123", "encoded_pass_123")).thenReturn(true);
        when(passwordEncoder.matches("OldPassword123", "encoded_pass_123")).thenReturn(true);

        assertThatThrownBy(() -> userService.changePassword("jane.doe@example.com", request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("New password cannot be the same");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should return paginated users for admin")
    void testGetAllUsers() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> usersPage = new PageImpl<>(List.of(sampleUser, sampleAdmin), pageable, 2);

        when(userRepository.findAll(any(Pageable.class))).thenReturn(usersPage);

        PageResponse<UserResponse> response = userService.getAllUsers(pageable);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(2);
        assertThat(response.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should get user by ID for admin")
    void testGetUserByIdSuccess() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));

        UserResponse response = userService.getUserById(1L);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getEmail()).isEqualTo("jane.doe@example.com");
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user ID not found")
    void testGetUserByIdNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should update user active status by admin")
    void testUpdateUserStatusSuccess() {
        UpdateUserStatusRequest request = UpdateUserStatusRequest.builder()
                .active(false)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(sampleAdmin));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.updateUserStatus(1L, request, "admin@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getActive()).isFalse();
        verify(userRepository).save(sampleUser);
    }

    @Test
    @DisplayName("Should prevent admin from deactivating own account")
    void testAdminSelfDeactivationPrevented() {
        UpdateUserStatusRequest request = UpdateUserStatusRequest.builder()
                .active(false)
                .build();

        when(userRepository.findById(2L)).thenReturn(Optional.of(sampleAdmin));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(sampleAdmin));

        assertThatThrownBy(() -> userService.updateUserStatus(2L, request, "admin@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("You cannot deactivate your own account");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should allow admin to delete another user")
    void testDeleteUserSuccess() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(sampleAdmin));

        userService.deleteUser(1L, "admin@example.com");

        assertThat(sampleUser.isDeleted()).isTrue();
        assertThat(sampleUser.isActive()).isFalse();
        assertThat(sampleUser.getDeletedAt()).isNotNull();
        verify(userRepository).save(sampleUser);
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    @DisplayName("Should prevent admin from deleting own account")
    void testAdminSelfDeletionPrevented() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(sampleAdmin));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(sampleAdmin));

        assertThatThrownBy(() -> userService.deleteUser(2L, "admin@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("You cannot delete your own account");

        verify(userRepository, never()).save(any(User.class));
    }
}
