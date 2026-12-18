package com.hyrrapp.identity.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class IdentitySecurityConfiguration {

    private final IdentityUserDetailsService userDetailsService;
    private final IdentityAuthenticationFilter authenticationFilter;
    private final InternalServiceAuthFilter internalAuthFilter;
    private final IdentityGatewayIngressFilter gatewayIngressFilter;
    private final IdentityAuthAuthorityFilter identityAuthAuthorityFilter;
    private final PasswordEncoder passwordEncoder;

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder);
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   CookieCsrfTokenRepository csrfTokenRepository) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .requireCsrfProtectionMatcher(IdentitySecurityConfiguration::requiresCookieCsrfProtection))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(authenticationProvider())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/csrf",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/api/auth/send-otp",
                                "/api/auth/verify-otp",
                                "/api/auth/2fa/verify",
                                "/api/auth/2fa/passkey/options",
                                "/api/auth/2fa/passkey/verify",
                                "/api/auth/2fa/recovery/verify",
                                "/api/auth/2fa/resend",
                                "/api/auth/oauth/**",
                                "/api/v1/identity/register",
                                "/api/v1/identity/login",
                                "/api/v1/identity/refresh",
                                "/api/v1/identity/forgot-password",
                                "/api/v1/identity/reset-password",
                                "/api/v1/identity/send-otp",
                                "/api/v1/identity/verify-otp",
                                "/actuator/**"
                        ).permitAll()
                        .requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayIngressFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(internalAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(identityAuthAuthorityFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(authenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(
            @Value("${hyrrapp.auth.refresh-cookie-secure:true}") boolean secureCookie) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieName(secureCookie ? "__Host-XSRF-TOKEN" : "XSRF-TOKEN");
        repository.setHeaderName("X-XSRF-TOKEN");
        repository.setCookieCustomizer(cookie -> cookie
                .path(secureCookie ? "/" : "/api")
                .secure(secureCookie)
                .sameSite("Strict"));
        return repository;
    }

    private static boolean requiresCookieCsrfProtection(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return false;
        String path = request.getServletPath();
        boolean cookieBackedAuthRoute = "/api/auth/refresh".equals(path)
                || "/api/v1/identity/refresh".equals(path)
                || "/api/auth/logout".equals(path);
        if (!cookieBackedAuthRoute || request.getCookies() == null) return false;
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if ("HYRR_REFRESH_TOKEN".equals(cookie.getName()) && !cookie.getValue().isBlank()) return true;
        }
        return false;
    }
}
