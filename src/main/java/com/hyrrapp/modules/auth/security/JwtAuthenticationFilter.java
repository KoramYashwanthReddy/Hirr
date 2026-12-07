package com.hyrrapp.modules.auth.security;

import com.hyrrapp.modules.auth.service.UserSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;
    private final CustomUserDetailsService customUserDetailsService;
    private final UserSessionService userSessionService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        return "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && tokenProvider.validateUserToken(jwt)) {
                String email = tokenProvider.getUsernameFromToken(jwt);
                Object rawUserId = tokenProvider.getClaimsFromToken(jwt).get("userId");
                Object rawCredentialVersion = tokenProvider.getClaimsFromToken(jwt).get("credentialVersion");
                long tokenUserId = rawUserId instanceof Number number ? number.longValue() : -1L;
                long tokenCredentialVersion = rawCredentialVersion instanceof Number number ? number.longValue() : 0L;

                if (!userSessionService.isSessionValid(email, jwt, request)) {
                    log.warn("Rejected request with a revoked or inactive authentication session");
                } else {
                    UserDetails userDetails = customUserDetailsService.loadUserByUsername(email);
                    boolean identityAndCredentialVersionMatch = !(userDetails instanceof UserPrincipal principal)
                            || (principal.getId() != null
                            && principal.getId().longValue() == tokenUserId
                            && principal.getCredentialVersion() == tokenCredentialVersion);
                    if (identityAndCredentialVersionMatch && userDetails.isEnabled()
                            && userDetails.isAccountNonLocked() && userDetails.isAccountNonExpired()) {
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        org.slf4j.MDC.put("userEmail", email);
                        userSessionService.registerSession(email, request);
                    }
                }
            }
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
            log.error("Could not establish authentication; request will continue unauthenticated ({})",
                    ex.getClass().getSimpleName());
        }

        filterChain.doFilter(request, response);
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken)) {
            String token = bearerToken.trim();
            if (token.length() > 7 && token.substring(0, 7).equalsIgnoreCase("Bearer ")) {
                return token.substring(7).trim();
            }
        }
        return null;
    }
}
