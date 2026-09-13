package com.hyrrapp.modules.websocket.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebSocketSessionRegistryTest {

    private WebSocketSessionRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new WebSocketSessionRegistry();
    }

    @Test
    @DisplayName("Should register and track session")
    void testRegisterSession() {
        registry.registerSession("user@example.com", "session-1");

        assertThat(registry.hasActiveSessions("user@example.com")).isTrue();
        assertThat(registry.getSessionsForUser("user@example.com")).contains("session-1");
    }

    @Test
    @DisplayName("Should remove session correctly")
    void testRemoveSession() {
        registry.registerSession("user@example.com", "session-1");
        registry.removeSession("user@example.com", "session-1");

        assertThat(registry.hasActiveSessions("user@example.com")).isFalse();
    }

    @Test
    @DisplayName("Should support multiple sessions per user")
    void testMultipleSessionsPerUser() {
        registry.registerSession("user@example.com", "session-1");
        registry.registerSession("user@example.com", "session-2");

        assertThat(registry.getSessionsForUser("user@example.com")).hasSize(2);
        assertThat(registry.getTotalActiveConnections()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should isolate sessions between users")
    void testUserIsolation() {
        registry.registerSession("userA@example.com", "session-A");
        registry.registerSession("userB@example.com", "session-B");

        assertThat(registry.getSessionsForUser("userA@example.com")).containsOnly("session-A");
        assertThat(registry.getSessionsForUser("userB@example.com")).containsOnly("session-B");
    }

    @Test
    @DisplayName("Should return false for user with no sessions")
    void testNoSessions() {
        assertThat(registry.hasActiveSessions("nobody@example.com")).isFalse();
    }
}
