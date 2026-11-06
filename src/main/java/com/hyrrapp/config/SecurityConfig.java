package com.hyrrapp.config;

import com.hyrrapp.modules.auth.security.CustomAccessDeniedHandler;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtAuthenticationEntryPoint;
import com.hyrrapp.modules.auth.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CustomUserDetailsService customUserDetailsService;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final CustomAccessDeniedHandler customAccessDeniedHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final com.hyrrapp.modules.integration.apikey.security.ApiKeyAuthenticationFilter apiKeyAuthenticationFilter;
    private final CorrelationFilter correlationFilter;
    private final RateLimitingFilter rateLimitingFilter;
    private final com.hyrrapp.modules.billing.security.protection.SafeHttpLoggingFilter safeHttpLoggingFilter;
    private final com.hyrrapp.common.communication.InternalServiceSecurityFilter internalServiceSecurityFilter;
    private final com.hyrrapp.gateway.GatewayHeaderSanitizationFilter gatewayHeaderSanitizationFilter;
    private final com.hyrrapp.common.tenant.TenantContextFilter tenantContextFilter;
    private final com.hyrrapp.modules.superadmin.security.PlatformMaintenanceFilter platformMaintenanceFilter;
    private final com.hyrrapp.common.cutover.LegacyMonolithDeprecationFilter legacyMonolithDeprecationFilter;

    @Value("${hyrrapp.security.cors.allowed-origins:}")
    private String allowedOriginsConfig;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.deny())
                        .xssProtection(Customizer.withDefaults())
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .cacheControl(Customizer.withDefaults())
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; script-src 'self' 'unsafe-inline' https:; style-src 'self' 'unsafe-inline' https:; img-src 'self' data: https:; font-src 'self' https: data:; frame-ancestors 'none'; connect-src 'self' https:;"))
                )
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(customAccessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/*.html",
                                "/*.js",
                                "/*.css",
                                "/**/*.js",
                                "/**/*.css",
                                "/auth/**",
                                "/landing/**",
                                "/app/**",
                                "/css/**",
                                "/js/**",
                                "/assets/**",
                                "/views/**",
                                "/admin/**",
                                "/favicon.ico",
                                "/login",
                                "/login/**",
                                "/register",
                                "/register/**",
                                "/forgot-password",
                                "/forgot-password/**",
                                "/reset-password",
                                "/reset-password/**",
                                "/device-trust",
                                "/device-trust/**",
                                "/2fa",
                                "/2fa/**",
                                "/onboarding",
                                "/onboarding/**",
                                "/pricing",
                                "/pricing/**",
                                "/about",
                                "/about/**",
                                "/contact",
                                "/contact/**",
                                "/careers",
                                "/careers/**",
                                "/blog",
                                "/blog/**",
                                "/company-register",
                                "/company-register/**",
                                "/terms",
                                "/terms/**",
                                "/privacy",
                                "/privacy/**",
                                "/help-center",
                                "/help-center/**",
                                "/guides",
                                "/guides/**",
                                "/templates",
                                "/templates/**",
                                "/trust-center",
                                "/trust-center/**",
                                "/system-status",
                                "/system-status/**",
                                "/data-policy",
                                "/data-policy/**",
                                "/organization",
                                "/organization/**",
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/send-otp",
                                "/api/auth/verify-otp",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/api/auth/oauth/**",
                                "/api/v1/identity/providers",
                                "/api/v1/identity/providers/*/authorize",
                                "/api/v1/identity/providers/*/callback",
                                "/api/auth/2fa/verify",
                                "/api/auth/2fa/resend",
                                "/api/company/register/**",
                                "/api/v1/company-verification/check-duplicates",
                                "/api/company/invitations/accept",
                                "/api/company/invitations/verify",
                                "/api/invitations/**",
                                "/api/calendar/*/callback",
                                "/api/v1/calendar/*/callback",
                                "/api/calendar/webhooks/**",
                                "/api/v1/calendar/webhooks/**",
                                "/api/v1/integrations/oauth/callback",
                                "/api/v1/integrations/oauth/callback/**",
                                "/api/v1/integrations/docs/**",
                                "/api/v1/integrations/portal/**",
                                "/api/skills/**",
                                "/api/v1/reference-data/**",
                                "/api/v1/search/**",
                                "/ws/**",
                                "/error",
                                "/actuator/health",
                                "/actuator/health/liveness",
                                "/actuator/health/readiness",
                                "/actuator/info",
                                "/api/v1/webhooks/payments/**",
                                "/api/webhooks/payments/**",
                                "/api/v1/billing/webhooks/**",
                                "/api/v1/billing/webhooks/payments/**",
                                "/api/v1/billing/webhook/**",
                                "/api/billing/webhook/**",
                                "/api/v1/integrations/webhooks/inbound/*",
                                "/api/v1/integrations/webhooks/inbound/instances/*",
                                "/api/v1/subscription/catalog/**",
                                "/api/subscription/catalog/**",
                                "/api/v1/plans/**",
                                "/api/plans/**",
                                "/api/v1/billing/plans/**",
                                "/api/billing/plans/**",
                                "/api/companies/public/**",
                                "/api/company/public/**",
                                "/api/v1/candidates/resumes/config",
                                "/api/v1/candidates/resumes/shared/**",
                                "/api/v1/gateway/info"
                        ).permitAll()
                        .requestMatchers(
                                org.springframework.http.HttpMethod.GET,
                                "/api/notifications/stream",
                                "/api/v1/notifications/stream",
                                "/api/v1/network/profiles/**",
                                "/api/v1/network/follows/**",
                                "/api/v1/network/recommendations/**",
                                "/api/follows/counts/**",
                                "/api/profile/view/**",
                                "/api/profile/user/**",
                                "/api/profile/{userId:[0-9]+}",
                                "/api/v1/profile/view/**",
                                "/api/v1/profile/user/**",
                                "/api/v1/profile/{userId:[0-9]+}",
                                "/api/v1/jobs",
                                "/api/v1/jobs/search",
                                "/api/v1/jobs/search/**",
                                "/api/v1/jobs/{id:[0-9]+}",
                                "/api/v1/jobs/{id:[0-9]+}/details",
                                "/api/v1/jobs/syndication/feed.xml",
                                "/api/v1/jobs/syndication/jobs.json",
                                "/api/jobs",
                                "/api/jobs/search",
                                "/api/jobs/search/**",
                                "/api/jobs/top-companies",
                                "/api/jobs/stats",
                                "/api/jobs/{id:[0-9]+}",
                                "/api/jobs/{id:[0-9]+}/details",
                                "/api/jobs/{id:[0-9]+}/star-status",
                                "/jobs/**",
                                "/sitemap.xml",
                                "/sitemap-jobs.xml",
                                "/robots.txt"
                        ).permitAll()
                        .requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")
                        .requestMatchers("/api/v1/billing/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/super-admin/billing/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/gateway/routes").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/admin/verifications/**", "/api/super-admin/verifications/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "MODERATOR")
                        .requestMatchers("/api/v1/verification/security/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/verification/operations/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/admin/operations/**", "/api/super-admin/operations/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/observability/**", "/api/super-admin/observability/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/actuator/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/super-admin/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/admin/**", "/api/v1/admin/**", "/api/app/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/workflows/**").authenticated()
                        .requestMatchers("/api/v1/eventbus/**").authenticated()
                        .requestMatchers("/api/v1/integrations/health/**").authenticated()
                        .requestMatchers("/api/company/**").authenticated()
                        .requestMatchers("/api/company-verification/**").authenticated()
                        .requestMatchers("/api/v1/company-verification/**").authenticated()
                        .requestMatchers("/api/recruiter/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")
                        .requestMatchers("/api/hiring-manager/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "HIRING_MANAGER")
                        .requestMatchers("/api/interviewer/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER")
                        .requestMatchers("/api/recruitment/**", "/api/v1/recruitment/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER")
                        .requestMatchers("/api/candidate/**", "/api/v1/candidate/**").authenticated()
                        .requestMatchers("/api/v1/recruiter/consistency/**", "/api/v1/admin/recruitment/consistency/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")
                        .requestMatchers("/api/v1/recruiter/consumer-inbox/**", "/api/v1/admin/recruitment/consumer-inbox/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")
                        .requestMatchers("/api/users/**").authenticated()
                        .requestMatchers("/api/jobs/**").authenticated()
                        .requestMatchers("/api/applications/**").authenticated()
                        .requestMatchers("/api/interviews/**").authenticated()
                        .requestMatchers("/api/dashboard/**").authenticated()
                        .requestMatchers("/api/notifications/**").authenticated()
                        .requestMatchers("/api/emails/**").authenticated()
                        .requestMatchers("/api/calendar/**").authenticated()
                        .requestMatchers("/api/v1/calendars/**").authenticated()
                        .requestMatchers("/api/v1/calendar-events/**").authenticated()
                        .requestMatchers("/api/preferences/**").authenticated()
                        .requestMatchers("/api/analytics/**").authenticated()
                        .requestMatchers("/api/reports/**").authenticated()
                        .requestMatchers("/api/v1/integrations/**").authenticated()
                        .requestMatchers("/api/v1/identity/**").authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(safeHttpLoggingFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(correlationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(gatewayHeaderSanitizationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(rateLimitingFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(internalServiceSecurityFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(apiKeyAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(tenantContextFilter, JwtAuthenticationFilter.class)
                .addFilterAfter(platformMaintenanceFilter, com.hyrrapp.common.tenant.TenantContextFilter.class)
                .addFilterAfter(legacyMonolithDeprecationFilter, com.hyrrapp.modules.superadmin.security.PlatformMaintenanceFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        if (allowedOriginsConfig != null && !allowedOriginsConfig.isBlank()) {
            List<String> origins = Arrays.stream(allowedOriginsConfig.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
            configuration.setAllowedOrigins(origins);
            configuration.setAllowCredentials(true);
        }

        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept", "Origin", "X-Request-ID", "X-Correlation-ID"));
        configuration.setExposedHeaders(List.of("Authorization", "X-Request-ID", "X-Correlation-ID"));
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
