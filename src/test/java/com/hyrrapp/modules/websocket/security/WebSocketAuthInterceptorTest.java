package com.hyrrapp.modules.websocket.security;

import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthInterceptorTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private MessageChannel channel;

    @Mock
    private SupportChatService supportChatService;

    private WebSocketAuthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketAuthInterceptor(jwtTokenProvider, userDetailsService, supportChatService);
    }

    private Message<?> buildConnectMessage(String authHeader) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (authHeader != null) {
            accessor.addNativeHeader("Authorization", authHeader);
        }
        accessor.setSessionId("test-session");
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    @DisplayName("Should authenticate valid JWT on CONNECT")
    void testValidJwtAuthenticates() {
        UserDetails userDetails = User.withUsername("user@example.com")
                .password("pass")
                .authorities(Collections.emptyList())
                .build();

        when(jwtTokenProvider.validateUserToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken("valid-token")).thenReturn("user@example.com");
        when(userDetailsService.loadUserByUsername("user@example.com")).thenReturn(userDetails);

        Message<?> message = buildConnectMessage("Bearer valid-token");
        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        verify(jwtTokenProvider).validateUserToken("valid-token");
    }

    @Test
    @DisplayName("Should reject CONNECT with no token")
    void testMissingTokenRejected() {
        Message<?> message = buildConnectMessage(null);

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    @DisplayName("Should reject CONNECT with invalid token")
    void testInvalidTokenRejected() {
        when(jwtTokenProvider.validateUserToken("bad-token")).thenReturn(false);

        Message<?> message = buildConnectMessage("Bearer bad-token");

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    @DisplayName("Should pass non-CONNECT messages through without authentication")
    void testNonConnectPassesThrough() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setSessionId("test-session");
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        verifyNoInteractions(jwtTokenProvider);
    }
}
