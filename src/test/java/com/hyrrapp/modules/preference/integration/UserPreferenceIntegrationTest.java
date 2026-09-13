package com.hyrrapp.modules.preference.integration;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.preference.dto.UserPreferenceRequest;
import com.hyrrapp.modules.preference.dto.UserPreferenceResponse;
import com.hyrrapp.modules.preference.service.UserPreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@org.springframework.transaction.annotation.Transactional
class UserPreferenceIntegrationTest {

    @Autowired
    private UserPreferenceService preferenceService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User userA;
    private User userB;

    @BeforeEach
    void setUp() {
        userA = userRepository.findByEmail("usera.pref@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("User A")
                        .email("usera.pref@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("User")
                        .lastName("A")
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build())
        );

        userB = userRepository.findByEmail("userb.pref@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("User B")
                        .email("userb.pref@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("User")
                        .lastName("B")
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build())
        );
    }

    @Test
    @DisplayName("Should initialize default preferences for new user")
    void testDefaultPreferencesCreation() {
        UserPreferenceResponse pref = preferenceService.getPreferences(userA.getEmail());

        assertThat(pref).isNotNull();
        assertThat(pref.getUserId()).isEqualTo(userA.getId());
        assertThat(pref.getTimezone()).isEqualTo("UTC");
        assertThat(pref.isNotificationsEnabled()).isTrue();
        assertThat(pref.isEmailEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should isolate preferences between User A and User B (IDOR protection)")
    void testUserIsolation() {
        UserPreferenceRequest requestA = UserPreferenceRequest.builder()
                .timezone("Asia/Kolkata")
                .notificationsEnabled(false)
                .build();

        preferenceService.updatePreferences(userA.getEmail(), requestA);

        UserPreferenceResponse prefA = preferenceService.getPreferences(userA.getEmail());
        UserPreferenceResponse prefB = preferenceService.getPreferences(userB.getEmail());

        assertThat(prefA.getTimezone()).isEqualTo("Asia/Kolkata");
        assertThat(prefA.isNotificationsEnabled()).isFalse();

        assertThat(prefB.getTimezone()).isEqualTo("UTC");
        assertThat(prefB.isNotificationsEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should support idempotent reset")
    void testResetPreferences() {
        UserPreferenceRequest request = UserPreferenceRequest.builder()
                .timezone("America/New_York")
                .notificationsEnabled(false)
                .build();

        preferenceService.updatePreferences(userA.getEmail(), request);
        UserPreferenceResponse reset = preferenceService.resetPreferences(userA.getEmail());

        assertThat(reset.getTimezone()).isEqualTo("UTC");
        assertThat(reset.isNotificationsEnabled()).isTrue();
    }
}
