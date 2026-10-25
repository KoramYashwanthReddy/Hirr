package com.hyrrapp.messaging.websocket;

import com.hyrrapp.messaging.security.ConversationAuthorizationGuard;
import com.hyrrapp.messaging.security.MessagingJwtTokenProvider;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class MessagingWebSocketAuthInterceptor implements ChannelInterceptor {

    private final MessagingJwtTokenProvider tokenProvider;
    private final ConversationAuthorizationGuard conversationGuard;
    private final MessagingWebSocketSessionRegistry sessionRegistry;

    private static final Pattern CONVERSATION_TOPIC_PATTERN = Pattern.compile("^/topic/conversations/(\\d+)$");

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {
            String token = extractToken(accessor);
            if (!StringUtils.hasText(token)) {
                log.warn("WebSocket CONNECT rejected: no JWT token provided");
                throw new org.springframework.security.core.AuthenticationException("Missing authentication token in STOMP headers") {};
            }

            if (!tokenProvider.validateToken(token)) {
                log.warn("WebSocket CONNECT rejected: invalid JWT token");
                throw new org.springframework.security.core.AuthenticationException("Invalid or expired authentication token") {};
            }

            Long userId = tokenProvider.getUserId(token);
            String email = tokenProvider.getEmail(token);
            String role = tokenProvider.getRole(token);
            Long companyId = tokenProvider.getCompanyId(token);

            MessagingPrincipal principal = MessagingPrincipal.of(userId, email, role, companyId);
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    principal, null, principal.getAuthorities()
            );

            accessor.setUser(auth);
            sessionRegistry.registerSession(String.valueOf(userId), accessor.getSessionId());
            log.info("WebSocket CONNECT authenticated for userId: {}, sessionId: {}", userId, accessor.getSessionId());
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            String destination = accessor.getDestination();
            Authentication userAuth = (Authentication) accessor.getUser();

            if (userAuth != null && userAuth.getPrincipal() instanceof MessagingPrincipal principal) {
                if (destination != null) {
                    Matcher matcher = CONVERSATION_TOPIC_PATTERN.matcher(destination);
                    if (matcher.matches()) {
                        Long conversationId = Long.parseLong(matcher.group(1));
                        try {
                            conversationGuard.validateConversationAccess(conversationId, principal.getId());
                            log.info("Authorized SUBSCRIBE: user {} -> {}", principal.getId(), destination);
                        } catch (AccessDeniedException ex) {
                            log.warn("Rejected unauthorized SUBSCRIBE: user {} -> {}", principal.getId(), destination);
                            throw ex;
                        }
                    }
                }
            } else {
                log.warn("Unauthenticated SUBSCRIBE attempt to {}", destination);
                throw new AccessDeniedException("Authentication required to subscribe to topics");
            }
        } else if (StompCommand.DISCONNECT.equals(command)) {
            Authentication userAuth = (Authentication) accessor.getUser();
            if (userAuth != null && userAuth.getPrincipal() instanceof MessagingPrincipal principal) {
                sessionRegistry.removeSession(String.valueOf(principal.getId()), accessor.getSessionId());
                log.info("WebSocket DISCONNECT: userId={}, sessionId={}", principal.getId(), accessor.getSessionId());
            }
        }

        return message;
    }

    private String extractToken(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        String tokenParam = accessor.getFirstNativeHeader("token");
        if (StringUtils.hasText(tokenParam)) {
            return tokenParam;
        }
        return null;
    }
}
