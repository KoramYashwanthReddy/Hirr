package com.hyrrapp.modules.support.chat;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import com.hyrrapp.modules.websocket.security.WebSocketAuthInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SupportChatWebSocketAuthorizationTest {
    private final com.hyrrapp.modules.auth.security.JwtTokenProvider jwtTokenProvider = mock(com.hyrrapp.modules.auth.security.JwtTokenProvider.class);
    private final com.hyrrapp.modules.auth.security.CustomUserDetailsService userDetailsService = mock(com.hyrrapp.modules.auth.security.CustomUserDetailsService.class);
    private final SupportChatService supportChatService = mock(SupportChatService.class);
    private final WebSocketAuthInterceptor interceptor =
            new WebSocketAuthInterceptor(jwtTokenProvider, userDetailsService, supportChatService);

    @Test
    void privateSessionSubscriptionChecksThatCallerIsParticipant() {
        interceptor.preSend(subscribe("/topic/chat.CHAT-ONE", user(41L, "ROLE_USER")), null);
        verify(supportChatService).requireSessionParticipant("CHAT-ONE", 41L, false);
    }

    @Test
    void supportQueueSubscriptionRejectsCustomerRole() {
        assertThatThrownBy(() -> interceptor.preSend(
                subscribe("/topic/support.queue.chats", user(41L, "ROLE_USER")), null))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(supportChatService);
    }

    @Test
    void sessionSubscriptionRejectsMissingPersistedPrincipal() {
        assertThatThrownBy(() -> interceptor.preSend(
                subscribe("/topic/chat.CHAT-ONE", new UsernamePasswordAuthenticationToken("user", null)), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void realtimeSubscriptionRequiresPersistedActiveIdentity() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/user/queue/realtime", null), null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/user/queue/realtime", user(41L, "ROLE_USER", false)), null))
                .isInstanceOf(AccessDeniedException.class);
        interceptor.preSend(subscribe("/user/queue/realtime", user(41L, "ROLE_USER")), null);
    }

    @Test
    void clientCannotPublishDirectlyToBrokerTopic() {
        assertThatThrownBy(() -> interceptor.preSend(send("/topic/support.queue.chats", user(41L, "ROLE_USER")), null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(send("/queue/realtime", user(41L, "ROLE_USER")), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    private Message<byte[]> send(String destination, UsernamePasswordAuthenticationToken authentication) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setSessionId("test-session");
        accessor.setDestination(destination);
        accessor.setUser(authentication);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<byte[]> subscribe(String destination, UsernamePasswordAuthenticationToken authentication) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setSessionId("test-session");
        accessor.setDestination(destination);
        accessor.setUser(authentication);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private UsernamePasswordAuthenticationToken user(Long id, String role) {
        return user(id, role, true);
    }

    private UsernamePasswordAuthenticationToken user(Long id, String role, boolean enabled) {
        UserPrincipal principal = UserPrincipal.builder().id(id).email("chat@example.test").enabled(enabled)
                .authorities(List.of(new SimpleGrantedAuthority(role))).build();
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }
}
