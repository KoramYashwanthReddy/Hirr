package com.hyrrapp.applications.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Component
public class ApplicationJwtAuthenticationFilter extends OncePerRequestFilter {
    private final SecretKey key; private final String issuer; private final String audience;
    public ApplicationJwtAuthenticationFilter(@Value("${hyrrapp.jwt.secret:${JWT_SECRET:}}") String secret,
            @Value("${hyrrapp.jwt.issuer:hyrrapp}") String issuer,
            @Value("${hyrrapp.jwt.audience:hyrrapp-api}") String audience) {
        byte[] bytes; try { bytes = Decoders.BASE64.decode(secret); } catch (RuntimeException e) { bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8); }
        if (bytes.length < 32 || issuer == null || issuer.isBlank() || audience == null || audience.isBlank()) throw new IllegalStateException("Valid JWT configuration is required");
        this.key=Keys.hmacShaKeyFor(bytes); this.issuer=issuer; this.audience=audience;
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        String header=request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) try {
            Claims c=Jwts.parser().verifyWith(key).requireIssuer(issuer).requireAudience(audience).build().parseSignedClaims(header.substring(7)).getPayload();
            Object rawId=c.get("userId"); String role=c.get("role",String.class);
            if ("USER".equals(c.get("typ",String.class)) && rawId instanceof Number id && role != null && !role.isBlank() && c.getSubject()!=null && UUID.fromString(c.getId())!=null) {
                var auth=new UsernamePasswordAuthenticationToken(id.longValue(),null,List.of(new SimpleGrantedAuthority("ROLE_"+role)));
                auth.setDetails(c); SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (RuntimeException ignored) { SecurityContextHolder.clearContext(); }
        chain.doFilter(request,response);
    }
}
