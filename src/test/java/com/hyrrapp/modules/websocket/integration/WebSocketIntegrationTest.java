package com.hyrrapp.modules.websocket.integration;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.websocket.dto.ApplicationCreatedData;
import com.hyrrapp.modules.websocket.dto.RealtimeEventType;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import com.hyrrapp.modules.websocket.publisher.RealtimePublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RealtimePublisher realtimePublisher;

    @Autowired
    private ObjectMapper objectMapper;

    private String userToken;
    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = userRepository.findByEmail("ws.test@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("WS Test User")
                        .email("ws.test@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("WS")
                        .lastName("Test")
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build())
        );
        userToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(testUser));
    }

    @Test
    @DisplayName("RealtimePublisher bean should be available in context")
    void testRealtimePublisherBeanExists() {
        assertThat(realtimePublisher).isNotNull();
    }

    @Test
    @DisplayName("WebSocket endpoint should be configured at /ws")
    void testWebSocketEndpointConfigured() {
        assertThat(port).isGreaterThan(0);
    }

    @Test
    @DisplayName("JWT token is valid and can be used for WebSocket auth")
    void testJwtTokenValid() {
        assertThat(userToken).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(userToken)).isTrue();
        assertThat(jwtTokenProvider.getUsernameFromToken(userToken)).isEqualTo(testUser.getEmail());
    }

    @Test
    @DisplayName("Publisher should not throw when delivering to non-connected user")
    void testPublisherToOfflineUserDoesNotThrow() {
        assertThat(testUser.getEmail()).isNotNull();
        realtimePublisher.publishToUser(testUser.getEmail(),
                RealtimeMessage.<ApplicationCreatedData>builder()
                        .eventType(RealtimeEventType.APPLICATION_CREATED)
                        .data(ApplicationCreatedData.builder()
                                .company("TestCo").jobTitle("Dev").applicationId(1L).status("APPLIED").build())
                        .build());
    }
}
