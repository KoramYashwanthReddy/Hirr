package com.hyrrapp.modules.websocket.security;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private static final Pattern TENANT_DESTINATION_PATTERN =
            Pattern.compile("^/(?:topic|app)/(?:company|tenant)\\.([0-9]+)(?:\\..*)?$");

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final SupportChatService supportChatService;
    private final ObjectProvider<TokenBlacklistService> tokenBlacklistProvider;
    private final ObjectProvider<TenantAuthorizationService> tenantAuthorizationProvider;

    public WebSocketAuthInterceptor(JwtTokenProvider jwtTokenProvider,
                                    CustomUserDetailsService userDetailsService,
                                    SupportChatService supportChatService) {
        this(jwtTokenProvider, userDetailsService, supportChatService, null, null);
    }

    @Autowired
    public WebSocketAuthInterceptor(JwtTokenProvider jwtTokenProvider,
                                    CustomUserDetailsService userDetailsService,
                                    SupportChatService supportChatService,
                                    ObjectProvider<TokenBlacklistService> tokenBlacklistProvider,
                                    ObjectProvider<TenantAuthorizationService> tenantAuthorizationProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.userDetailsService = userDetailsService;
        this.supportChatService = supportChatService;
        this.tokenBlacklistProvider = tokenBlacklistProvider;
        this.tenantAuthorizationProvider = tenantAuthorizationProvider;
    }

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

            if (!jwtTokenProvider.validateUserToken(token)) {
                log.warn("WebSocket CONNECT rejected: invalid or expired JWT");
                throw new org.springframework.security.core.AuthenticationException("Invalid or expired JWT token") {};
            }

            TokenBlacklistService blacklistService = tokenBlacklistProvider != null
                    ? tokenBlacklistProvider.getIfAvailable() : null;
            if (blacklistService != null && blacklistService.isTokenBlacklisted(token)) {
                log.warn("WebSocket CONNECT rejected: blacklisted JWT token");
                throw new org.springframework.security.core.AuthenticationException("Token has been revoked") {};
            }

            String username = jwtTokenProvider.getUsernameFromToken(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            if (!userDetails.isEnabled() || !userDetails.isAccountNonLocked() || !userDetails.isAccountNonExpired()) {
                log.warn("WebSocket CONNECT rejected: user account is inactive or unavailable [{}]", maskEmail(username));
                throw new org.springframework.security.core.AuthenticationException("User account is unavailable") {};
            }

            if (userDetails instanceof UserPrincipal principal) {
                Claims claims = jwtTokenProvider.getClaimsFromToken(token);
                if (claims != null && claims.get("credentialVersion") instanceof Number num
                        && principal.getCredentialVersion() != num.longValue()) {
                    log.warn("WebSocket CONNECT rejected: stale credential version [{}]", maskEmail(username));
                    throw new org.springframework.security.core.AuthenticationException("Credentials rotated; re-authentication required") {};
                }
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

            accessor.setUser(authentication);
            log.info("WebSocket CONNECT authenticated for session: {}", accessor.getSessionId());
        }

        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            requireActivePrincipal(accessor, "Authentication is required to subscribe to WebSocket destinations");
            authorizeTenantDestination(accessor);
            authorizeSupportChatSubscription(accessor);
        }

        if (StompCommand.SEND.equals(accessor.getCommand())) {
            authorizeInboundMessage(accessor);
        }

        return message;
    }

    private void authorizeInboundMessage(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (!StringUtils.hasText(destination)) {
            return;
        }
        UserPrincipal principal = requireAuthenticatedPrincipal(accessor, "Authentication is required to send WebSocket messages");
        requireActivePrincipal(accessor, "Principal lifecycle does not permit WebSocket messaging");
        if (!destination.startsWith("/app/")) {
            throw new AccessDeniedException("Client messages must use an application destination");
        }
        authorizeTenantDestination(accessor);
        if (destination.startsWith("/app/chat.")) {
            String sessionId = destination.substring("/app/chat.".length());
            int slashIdx = sessionId.indexOf('/');
            if (slashIdx > 0) {
                sessionId = sessionId.substring(0, slashIdx);
            }
            if (sessionId.isBlank()) {
                throw new AccessDeniedException("Invalid chat destination");
            }
            boolean supportStaff = isSupportStaff((Authentication) accessor.getUser());
            supportChatService.requireSessionParticipant(sessionId, principal.getId(), supportStaff);
        }
    }

    private void authorizeTenantDestination(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (!StringUtils.hasText(destination)) {
            return;
        }
        Matcher matcher = TENANT_DESTINATION_PATTERN.matcher(destination);
        if (!matcher.matches()) {
            return;
        }
        UserPrincipal principal = requireAuthenticatedPrincipal(accessor, "Authenticated principal required for tenant WebSocket destination");
        long tenantId = Long.parseLong(matcher.group(1));
        TenantAuthorizationService tenantAuth = tenantAuthorizationProvider != null
                ? tenantAuthorizationProvider.getIfAvailable() : null;
        if (tenantAuth == null || !tenantAuth.isUserAuthorizedForTenant(principal.getId(), tenantId)) {
            throw new AccessDeniedException("Tenant membership required for WebSocket destination");
        }
    }

    private UserPrincipal requireAuthenticatedPrincipal(StompHeaderAccessor accessor, String message) {
        if (!(accessor.getUser() instanceof Authentication authentication)
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || principal.getId() == null) {
            throw new AccessDeniedException(message);
        }
        return principal;
    }

    private UserPrincipal requireActivePrincipal(StompHeaderAccessor accessor, String message) {
        UserPrincipal principal = requireAuthenticatedPrincipal(accessor, message);
        if (!principal.isEnabled() || !principal.isAccountNonLocked() || !principal.isAccountNonExpired()) {
            throw new AccessDeniedException(message);
        }
        return principal;
    }

    private void authorizeSupportChatSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null || (!destination.startsWith("/topic/chat.")
                && !"/topic/support.queue.chats".equals(destination))) {
            return;
        }
        Authentication authentication = (Authentication) accessor.getUser();
        UserPrincipal principal = requireAuthenticatedPrincipal(
                accessor, "A persisted authenticated identity is required to subscribe to support chat");

        if ("/topic/support.queue.chats".equals(destination)) {
            if (!isSupportStaff(authentication)) {
                throw new AccessDeniedException("Only support staff may subscribe to the chat queue");
            }
            return;
        }

        String sessionId = destination.substring("/topic/chat.".length());
        if (sessionId.isBlank() || sessionId.contains("/")) {
            throw new AccessDeniedException("Invalid chat session destination");
        }
        supportChatService.requireSessionParticipant(sessionId, principal.getId(), isSupportStaff(authentication));
    }

    private boolean isSupportStaff(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream().anyMatch(authority -> {
            String role = authority.getAuthority();
            return role.startsWith("ROLE_SUPPORT_") || "ROLE_ADMIN".equals(role) || "ROLE_SUPER_ADMIN".equals(role);
        });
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
