package com.hyrrapp.identity.security;

import com.hyrrapp.identity.service.IdentityRefreshTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class IdentityAuthenticationFilter extends OncePerRequestFilter {

    private final IdentityJwtTokenProvider tokenProvider;
    private final IdentityUserDetailsService userDetailsService;
    private final IdentityRefreshTokenService refreshTokenService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && tokenProvider.validateToken(jwt)) {
                String username = tokenProvider.getUsernameFromToken(jwt);
                Object rawVersion = tokenProvider.getClaimsFromToken(jwt).get("credentialVersion");
                long tokenCredentialVersion = rawVersion instanceof Number number ? number.longValue() : 0L;

                var claims = tokenProvider.getClaimsFromToken(jwt);
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                if (!(userDetails instanceof IdentityUserPrincipal principal)
                        || principal.getCredentialVersion() != tokenCredentialVersion
                        || !principal.getId().equals(((Number) claims.get("userId")).longValue())
                        || !refreshTokenService.isAccessTokenSessionActive(claims)) {
                    SecurityContextHolder.clearContext();
                } else {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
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
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
