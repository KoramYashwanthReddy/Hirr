package com.hyrrapp.modules.websocket.security;

import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final SupportChatService supportChatService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = extractToken(accessor);

            if (!StringUtils.hasText(token)) {
                log.warn("WebSocket CONNECT rejected: no JWT token provided");
                throw new org.springframework.security.core.AuthenticationException("No authentication token provided") {};
            }

            if (!jwtTokenProvider.validateToken(token)) {
                log.warn("WebSocket CONNECT rejected: invalid or expired JWT");
                throw new org.springframework.security.core.AuthenticationException("Invalid or expired JWT token") {};
            }

            String username = jwtTokenProvider.getUsernameFromToken(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            if (!userDetails.isEnabled()) {
                log.warn("WebSocket CONNECT rejected: user account is disabled [{}]", maskEmail(username));
                throw new org.springframework.security.core.AuthenticationException("User account is disabled") {};
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

            accessor.setUser(authentication);
            log.info("WebSocket CONNECT authenticated for session: {}", accessor.getSessionId());
        }

        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            authorizeSupportChatSubscription(accessor);
        }

        return message;
    }

    private void authorizeSupportChatSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null || (!destination.startsWith("/topic/chat.")
                && !"/topic/support.queue.chats".equals(destination))) {
            return;
        }
        if (!(accessor.getUser() instanceof Authentication authentication)
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || principal.getId() == null) {
            throw new AccessDeniedException("A persisted authenticated identity is required to subscribe to support chat");
        }

        if ("/topic/support.queue.chats".equals(destination)) {
            boolean supportRole = authentication.getAuthorities().stream().anyMatch(authority -> {
                String role = authority.getAuthority();
                return role.startsWith("ROLE_SUPPORT_") || "ROLE_ADMIN".equals(role) || "ROLE_SUPER_ADMIN".equals(role);
            });
            if (!supportRole) {
                throw new AccessDeniedException("Only support staff may subscribe to the chat queue");
            }
            return;
        }

        String sessionId = destination.substring("/topic/chat.".length());
        if (sessionId.isBlank() || sessionId.contains("/")) {
            throw new AccessDeniedException("Invalid chat session destination");
        }
        boolean supportStaff = authentication.getAuthorities().stream().anyMatch(authority -> {
            String role = authority.getAuthority();
            return role.startsWith("ROLE_SUPPORT_") || "ROLE_ADMIN".equals(role) || "ROLE_SUPER_ADMIN".equals(role);
        });
        supportChatService.requireSessionParticipant(sessionId, principal.getId(), supportStaff);
    }

    private String extractToken(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        String tokenHeader = accessor.getFirstNativeHeader("token");
        if (StringUtils.hasText(tokenHeader)) {
            return tokenHeader;
        }
        return null;
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int atIndex = email.indexOf('@');
        return email.substring(0, Math.min(2, atIndex)) + "***" + email.substring(atIndex);
    }
}
