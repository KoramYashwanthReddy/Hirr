package com.hyrrapp.config;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminUserInitializer adminUserInitializer;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(adminUserInitializer, "adminEmail", "admin@hyrrapp.com");
        ReflectionTestUtils.setField(adminUserInitializer, "adminPassword", "AdminPassword123");
        ReflectionTestUtils.setField(adminUserInitializer, "adminName", "System Admin");
    }

    @Test
    @DisplayName("Should bootstrap admin user when not present in database")
    void testBootstrapAdminWhenNotPresent() {
        when(userRepository.existsByEmail("admin@hyrrapp.com")).thenReturn(false);
        when(passwordEncoder.encode("AdminPassword123")).thenReturn("encoded_admin_pass");

        adminUserInitializer.run();

        verify(passwordEncoder).encode("AdminPassword123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should skip bootstrap if admin user already exists")
    void testSkipBootstrapWhenAdminAlreadyExists() {
        when(userRepository.existsByEmail("admin@hyrrapp.com")).thenReturn(true);

        adminUserInitializer.run();

        verify(passwordEncoder, never()).encode(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should skip bootstrap if admin credentials not configured")
    void testSkipBootstrapWhenCredentialsEmpty() {
        ReflectionTestUtils.setField(adminUserInitializer, "adminEmail", "");
        ReflectionTestUtils.setField(adminUserInitializer, "adminPassword", "");

        adminUserInitializer.run();

        verify(userRepository, never()).existsByEmail(anyString());
        verify(userRepository, never()).save(any(User.class));
    }
}
