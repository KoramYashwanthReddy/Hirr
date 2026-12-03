package com.hyrrapp.modules.auth.entity;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class UserLifecycleSecurityTest {

    @Test
    void nullTwoFactorFlagFailsClosedDuringEntityUpdate() {
        User user = User.builder()
                .email("security-test@example.com")
                .firstName("Security")
                .lastName("Test")
                .password("hashed-password")
                .twoFactorEnabled(null)
                .build();

        ReflectionTestUtils.invokeMethod(user, "onUpdate");

        assertFalse(user.isTwoFactorEnabled(),
                "A legacy/null 2FA value must not become enabled during an unrelated update");
        assertNotNull(user.getUpdatedAt());
    }
}
