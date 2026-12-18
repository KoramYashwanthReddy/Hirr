package com.hyrrapp.config;

import com.hyrrapp.modules.auth.security.CustomAccessDeniedHandler;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtAuthenticationEntryPoint;
import com.hyrrapp.modules.auth.security.JwtAuthenticationFilter;
import jakarta.servlet.DispatcherType;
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
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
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
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   CookieCsrfTokenRepository csrfTokenRepository) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .requireCsrfProtectionMatcher(SecurityConfig::requiresCookieCsrfProtection))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.sameOrigin())
                        .xssProtection(Customizer.withDefaults())
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .cacheControl(Customizer.withDefaults())
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; " +
                                "script-src 'self' https://checkout.razorpay.com https://*.razorpay.com; " +
                                "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
                                "img-src 'self' data: https: blob:; " +
                                "font-src 'self' https://fonts.gstatic.com data:; " +
                                "frame-src 'self' https://api.razorpay.com https://*.razorpay.com https://checkout.razorpay.com; " +
                                "frame-ancestors 'self'; " +
                                "connect-src 'self' https://api.razorpay.com https://*.razorpay.com https://lumberjack.razorpay.com;"))
                )
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(customAccessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/*.html",
                                "/**/*.html",
                                "/*.js",
                                "/*.css",
                                "/**/*.js",
                                "/**/*.css",
                                "/**/*.png",
                                "/**/*.jpg",
                                "/**/*.jpeg",
                                "/**/*.gif",
                                "/**/*.svg",
                                "/**/*.ico",
                                "/**/*.webp",
                                "/**/*.woff",
                                "/**/*.woff2",
                                "/**/*.ttf",
                                "/**/*.map",
                                "/auth/**",
                                "/dist/**",
                                "/landing/**",
                                "/app/**",
                                "/css/**",
                                "/js/**",
                                "/assets/**",
                                "/views/**",
                                "/admin/**",
                                "/favicon.ico",
                                "/home",
                                "/home/**",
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
                                "/invitation",
                                "/invitation/**",
                                "/welcome",
                                "/welcome/**",
                                "/app/welcome",
                                "/app/welcome/**",
                                "/onboarding",
                                "/onboarding/**",
                                "/app/onboarding",
                                "/app/onboarding/**",
                                "/system-admin",
                                "/system-admin/**",
                                "/security-admin",
                                "/security-admin/**",
                                "/compliance-admin",
                                "/compliance-admin/**",
                                "/audit-admin",
                                "/audit-admin/**",
                                "/finance-admin",
                                "/finance-admin/**",
                                "/billing-admin",
                                "/billing-admin/**",
                                "/billing-operations",
                                "/billing-operations/**",
                                "/refund-disputes",
                                "/refund-disputes/**",
                                "/revenue-tax",
                                "/revenue-tax/**",
                                "/credits-entitlement",
                                "/credits-entitlement/**",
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
                                "/api/auth/csrf",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/auth/send-otp",
                                "/api/auth/verify-otp",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/api/auth/oauth/**",
                                "/api/v1/identity/providers",
                                "/api/v1/identity/providers/*/authorize",
                                "/api/v1/identity/providers/*/callback",
                                "/api/auth/2fa/verify",
                                "/api/auth/2fa/passkey/options",
                                "/api/auth/2fa/passkey/verify",
                                "/api/auth/2fa/resend",
                                "/api/auth/2fa/recovery/verify",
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
                                "/400",
                                "/400/**",
                                "/401",
                                "/401/**",
                                "/403",
                                "/403/**",
                                "/404",
                                "/404/**",
                                "/429",
                                "/429/**",
                                "/500",
                                "/500/**",
                                "/503",
                                "/503/**",
                                "/unauthorized",
                                "/unauthorized/**",
                                "/forbidden",
                                "/forbidden/**",
                                "/error",
                                "/error/**",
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
                                "/api/v1/gateway/info",
                                "/api/v1/jobs/features/**",
                                "/api/jobs/features/**",
                                "/api/v1/jobs/feedback/experience",
                                "/api/v1/security/email-domain-checks",
                                "/api/security/email-domain-checks",
                                "/api/v1/public/status/**",
                                "/api/v1/support/incident-communications/public-status/**",
                                "/api/v1/sso/initiate",
                                "/api/v1/sso/callback",
                                "/api/v1/scim/v2/**",
                                "/api/v1/audit/catalog",
                                "/api/v1/operations/catalog",
                                "/api/v1/support/copilot/catalog",
                                "/api/v1/support/self-service-portal/catalog",
                                "/api/v1/support/self-service-portal/home",
                                "/api/v1/support/self-service-portal/articles/**",
                                "/api/v1/support/self-service-portal/contextual-help",
                                "/api/v1/support/omnichannel/catalog",
                                "/api/v1/support/omnichannel/channels",
                                "/api/v1/support/omnichannel/webhooks/**",
                                "/api/v1/support/analytics/bi/catalog",
                                "/api/v1/telemetry/**"
                        ).permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/audit/**")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/audit/integrity/verify")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN")
                        .requestMatchers("/api/v1/audit/**")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "COMPLIANCE_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/iam/analytics/**")
                        .hasAnyRole("SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/iam/performance/**")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN")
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
                                "/api/v1/jobs/{id:[0-9]+}/verification-evidence",
                                "/api/v1/referrals/tokens/resolve/**",
                                "/api/v1/referrals/attributions/establish",
                                "/r/**",
                                "/api/v1/jobs/syndication/feed.xml",
                                "/api/v1/jobs/syndication/jobs.json",
                                "/api/jobs",
                                "/api/jobs/search",
                                "/api/jobs/search/**",
                                "/api/jobs/top-companies",
                                "/api/jobs/stats",
                                "/api/jobs/{id:[0-9]+}",
                                "/api/jobs/{id:[0-9]+}/details",
                                "/api/jobs/{id:[0-9]+}/verification-evidence",
                                "/api/jobs/{id:[0-9]+}/star-status",
                                "/jobs/**",
                                "/sitemap.xml",
                                "/sitemap-jobs.xml",
                                "/robots.txt"
                        ).permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/v1/referrals/velocity/check", "/api/referrals/velocity/check",
                                "/api/v1/referrals/anomalies/evaluate", "/api/referrals/anomalies/evaluate")
                        .authenticated()
                        .requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")
                        .requestMatchers("/api/v1/iam/enforcement/**", "/api/v1/iam/domain-adapters/**", "/api/v1/iam/policy-consumers/**", "/api/v1/iam/decision-parity/**", "/api/v1/iam/enforcement-discrepancies/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN")
                        .requestMatchers("/api/v1/system-roles/billing/**", "/api/system-admin/billing/**", "/api/super-admin/billing/**", "/api/v1/billing/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN")
                        .requestMatchers("/api/v1/gateway/routes").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers("/api/v1/system-roles/verifications/**", "/api/system-admin/verifications/**", "/api/admin/verifications/**", "/api/super-admin/verifications/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "COMPLIANCE_ADMIN", "MODERATOR")
                        .requestMatchers("/api/v1/system-roles/security/**", "/api/system-admin/security/**", "/api/v1/verification/security/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN")
                        .requestMatchers("/api/v1/verification/operations/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers("/api/v1/system-roles/operations/**", "/api/system-admin/operations/**", "/api/v1/admin/operations/**", "/api/super-admin/operations/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN")
                        .requestMatchers("/api/v1/system-roles/observability/**", "/api/system-admin/observability/**", "/api/v1/observability/**", "/api/super-admin/observability/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN")
                        .requestMatchers("/actuator/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers("/api/super-admin/features", "/api/super-admin/features/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/v1/system-roles/**", "/api/system-admin/**", "/api/v1/system-admin/**", "/api/super-admin/**", "/api/v1/superadmin/**", "/api/superadmin/**").hasAnyRole("SUPER_ADMIN", "SYSTEM_ADMIN", "ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN")
                        .requestMatchers("/api/admin/**", "/api/v1/admin/**", "/api/app/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "COMPLIANCE_ADMIN", "AUDIT_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN")
                        .requestMatchers("/api/v1/support/security/findings/*/verify").hasAnyRole("SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN", "SECURITY_ADMIN")
                        .requestMatchers("/api/v1/support/security/**").hasAnyRole("SUPPORT_AUDITOR", "SUPPORT_QUALITY_AUDITOR", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN", "SECURITY_ADMIN")
                        .requestMatchers("/api/v1/support/privacy/**").authenticated()
                        .requestMatchers("/api/v1/support/compliance/**").authenticated()
                        .requestMatchers("/api/v1/support/incidents/**").authenticated()
                        .requestMatchers("/api/v1/support/financial/**").authenticated()
                        .requestMatchers("/api/v1/support/processing/**").authenticated()
                        .requestMatchers("/api/v1/support/continuity/**").authenticated()
                        .requestMatchers("/api/v1/support/accessibility/**").authenticated()
                        .requestMatchers("/api/v1/support/slo/**").authenticated()
                        .requestMatchers("/api/v1/company/*/sso/**").authenticated()
                        .requestMatchers("/api/v1/support/sso/**").authenticated()
                        .requestMatchers("/api/v1/support/audit-platform/**").authenticated()
                        .requestMatchers("/api/v1/support/copilot/**").authenticated()
                        .requestMatchers("/api/v1/support/analytics/bi/**").authenticated()
                        .requestMatchers("/api/v1/support/security-protection/**").authenticated()
                        .requestMatchers("/api/v1/support/security-operations/**").authenticated()
                        .requestMatchers("/api/v1/support/observability/**").authenticated()
                        .requestMatchers("/api/v1/support/health-monitoring/**").authenticated()
                        .requestMatchers("/api/v1/support/resilience/**").authenticated()
                        .requestMatchers("/api/v1/support/performance/**").authenticated()
                        .requestMatchers("/api/v1/support/recovery/**").authenticated()
                        .requestMatchers("/api/v1/support/delivery/**").authenticated()
                        .requestMatchers("/api/v1/support/orchestration/**").authenticated()
                        .requestMatchers("/api/v1/support/contract-governance/**").authenticated()
                        .requestMatchers("/api/v1/support/data-migration/**").authenticated()
                        .requestMatchers("/api/v1/support/release-governance/**").authenticated()
                        .requestMatchers("/api/v1/support/workflow-verification/**").authenticated()
                        .requestMatchers("/api/v1/support/integration-testing/**").authenticated()
                        .requestMatchers("/api/v1/support/acceptance-testing/**").authenticated()
                        .requestMatchers("/api/v1/support/load-recovery/**").authenticated()
                        .requestMatchers("/api/v1/support/roadmap-closure/**").authenticated()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/support/audit/**")
                            .hasAnyRole("SUPPORT_AUDITOR", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN")
                        .requestMatchers("/api/v1/support/audit/**").hasAnyRole("SUPPORT_AUDITOR", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN")
                        .requestMatchers("/api/v1/support/requirements/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/architecture/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/matrix/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/governance/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/build/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/config/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/discovery/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/gateway/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/deployment/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/contracts/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/events/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/persistence/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/migrations/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/identity/**").hasAnyRole("SUPPORT_ADMIN", "SUPPORT_AUDITOR", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/authorization/**").hasAnyRole("SUPPORT_ADMIN", "SUPPORT_AUDITOR", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/support/teams/**")
                            .hasAnyRole("SUPPORT_MANAGER", "SUPPORT_ADMIN", "SUPPORT_AUDITOR", "ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers("/api/v1/support/teams/**").hasAnyRole("SUPPORT_MANAGER", "SUPPORT_ADMIN", "SUPPORT_AUDITOR", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/verification/**").hasAnyRole("SUPPORT_SPECIALIST", "SUPPORT_MANAGER", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/tenant-isolation/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/tickets/*/internal-notes/**").hasAnyRole("SUPPORT_AGENT", "SUPPORT_SPECIALIST", "SUPPORT_MANAGER", "SUPPORT_ADMIN", "SUPPORT_AUDITOR", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/tickets/summary").hasAnyRole("SUPPORT_AGENT", "SUPPORT_SPECIALIST", "SUPPORT_MANAGER", "SUPPORT_ADMIN", "SUPPORT_AUDITOR", "ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/support/tickets/agent/**")
                            .hasAnyRole("SUPPORT_AGENT", "SUPPORT_SPECIALIST", "SUPPORT_MANAGER", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers("/api/v1/support/tickets/agent/**").hasAnyRole("SUPPORT_AGENT", "SUPPORT_SPECIALIST", "SUPPORT_MANAGER", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/tickets/audits").hasAnyRole("SUPPORT_AUDITOR", "SUPPORT_MANAGER", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/tickets/**").authenticated()
                        .requestMatchers("/api/v1/support/classification/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/classification/**").authenticated()
                        .requestMatchers("/api/v1/support/priority-classification/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/priority-classification/**").authenticated()
                        .requestMatchers("/api/v1/support/lifecycle/summary").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/support/lifecycle/statuses").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/support/lifecycle/transitions").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/lifecycle/**").authenticated()
                        .requestMatchers("/api/v1/support/history/summary").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/support/tickets/*/resolution").hasAnyRole("ADMIN", "SUPER_ADMIN", "SUPPORT_AGENT", "SUPPORT_LEAD")
                        .requestMatchers("/api/v1/support/history/**").authenticated()
                        .requestMatchers("/api/v1/support/customer/**").authenticated()
                        .requestMatchers("/api/v1/support/agent/**").authenticated()
                        .requestMatchers("/api/v1/support/preferences/**").authenticated()
                        .requestMatchers("/api/v1/support/ticket-requests/**").authenticated()
                        .requestMatchers("/api/v1/support/queues/**").authenticated()
                        .requestMatchers("/api/v1/support/routing-rules/**").authenticated()
                        .requestMatchers("/api/v1/support/agents/**").authenticated()
                        .requestMatchers("/api/v1/support/tenant-security/**").authenticated()
                        .requestMatchers("/api/v1/support/iam-security/**").authenticated()
                        .requestMatchers("/api/v1/support/secrets-management/**").authenticated()
                        .requestMatchers("/api/v1/support/supply-chain/**").authenticated()
                        .requestMatchers("/api/v1/support/privacy/**").authenticated()
                        .requestMatchers("/api/v1/support/compliance/**").authenticated()
                        .requestMatchers("/api/v1/support/incidents/**").authenticated()
                        .requestMatchers("/api/v1/support/financial/**").authenticated()
                        .requestMatchers("/api/v1/support/processing/**").authenticated()
                        .requestMatchers("/api/v1/support/continuity/**").authenticated()
                        .requestMatchers("/api/v1/support/accessibility/**").authenticated()
                        .requestMatchers("/api/v1/support/slo/**").authenticated()
                        .requestMatchers("/api/v1/company/*/sso/**").authenticated()
                        .requestMatchers("/api/v1/support/sso/**").authenticated()
                        .requestMatchers("/api/v1/support/manager/**").hasAnyRole("SUPPORT_MANAGER", "SUPPORT_ADMIN", "ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/support/skills/**").authenticated()
                        .requestMatchers("/api/v1/support/attachments/**").authenticated()
                        .requestMatchers("/api/v1/workflows/**").authenticated()
                        .requestMatchers("/api/v1/eventbus/**").authenticated()
                        .requestMatchers("/api/v1/integrations/health/**").authenticated()
                        .requestMatchers("/api/company/**").authenticated()
                        .requestMatchers("/api/company-verification/**").authenticated()
                        .requestMatchers("/api/v1/company-verification/**").authenticated()
                        .requestMatchers("/api/v1/companies/*/referral-tax/**").authenticated()
                        .requestMatchers("/api/v1/companies/*/ledger/**").authenticated()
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
        return createPasswordEncoder();
    }

    static PasswordEncoder createPasswordEncoder() {
        DelegatingPasswordEncoder encoder = new DelegatingPasswordEncoder("argon2", Map.of(
                "argon2", new Argon2PasswordEncoder(16, 32, 1, 65_536, 3),
                "bcrypt", new BCryptPasswordEncoder(10)
        ));
        // Keep compatibility with historical BCrypt hashes; successful logins are re-encoded as Argon2id.
        encoder.setDefaultPasswordEncoderForMatches(new BCryptPasswordEncoder(10));
        return encoder;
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
        boolean cookieBackedAuthRoute = "/api/auth/refresh".equals(path) || "/api/auth/logout".equals(path);
        if (!cookieBackedAuthRoute || request.getCookies() == null) return false;
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if ("HYRR_REFRESH_TOKEN".equals(cookie.getName()) && !cookie.getValue().isBlank()) return true;
        }
        return false;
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
        configuration.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "X-Requested-With",
                "Accept",
                "Origin",
                "X-Request-ID",
                "X-Correlation-ID",
                "X-Company-ID",
                "X-XSRF-TOKEN",
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent"
        ));
        configuration.setExposedHeaders(List.of(
                "Authorization",
                "X-Request-ID",
                "X-Correlation-ID",
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent",
                "X-Total-Count"
        ));
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
