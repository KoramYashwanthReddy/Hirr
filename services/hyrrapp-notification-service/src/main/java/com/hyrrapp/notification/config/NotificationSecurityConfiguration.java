package com.hyrrapp.notification.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.contract.ApiContractDeprecationFilter;
import com.hyrrapp.notification.security.InternalNotificationAuthFilter;
import com.hyrrapp.notification.security.NotificationJwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class NotificationSecurityConfiguration {

    private final NotificationJwtAuthenticationFilter jwtFilter;
    private final InternalNotificationAuthFilter internalAuthFilter;
    private final ApiContractDeprecationFilter deprecationFilter;

    @Bean
    public SecurityFilterChain notificationSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            ObjectMapper mapper = new ObjectMapper();
                            response.getWriter().write(mapper.writeValueAsString(Map.of(
                                    "success", false,
                                    "message", "Authentication is required to access notification resources"
                            )));
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            ObjectMapper mapper = new ObjectMapper();
                            response.getWriter().write(mapper.writeValueAsString(Map.of(
                                    "success", false,
                                    "message", "Access denied: insufficient privileges for notification administrative resource"
                            )));
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/internal/**").authenticated()
                        .requestMatchers("/ws/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/admin/notification-policies/**", "/api/v1/admin/notification-policies/**")
                                .hasAnyRole("ADMIN", "SUPERADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "INTERNAL_SERVICE")
                        .requestMatchers("/api/admin/email-template-studio/**", "/api/v1/admin/email-template-studio/**")
                                .hasAnyRole("ADMIN", "SUPERADMIN", "SUPER_ADMIN", "ADMIN_READONLY", "AUDITOR", "INTERNAL_SERVICE")
                        .requestMatchers("/api/admin/observability/**", "/api/v1/admin/observability/**")
                                .hasAnyRole("ADMIN", "SUPERADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "INTERNAL_SERVICE")
                        .requestMatchers("/api/admin/**", "/api/v1/admin/**").hasAnyRole("ADMIN", "SUPERADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE")
                        .requestMatchers("/api/tenant/notification-configuration/**", "/api/v1/tenant/notification-configuration/**")
                                .hasAnyRole("COMPANY_ADMIN", "RECRUITER", "ADMIN", "SUPERADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE")
                        .requestMatchers("/api/tenant/portability/**", "/api/v1/tenant/portability/**")
                                .hasAnyRole("COMPANY_ADMIN", "RECRUITER", "ADMIN", "SUPERADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/notifications").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/notifications/*/read").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/notifications/stream", "/api/v1/notifications/stream").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/notifications/push/vapid-public-key", "/api/v1/notifications/push/vapid-public-key").permitAll()
                        .requestMatchers("/api/notifications/**", "/api/v1/notifications/**").authenticated()
                        .requestMatchers("/api/notification-preferences/**", "/api/v1/notification-preferences/**").authenticated()
                        .requestMatchers("/api/notification-catalog/**", "/api/v1/notification-catalog/**").authenticated()
                        .requestMatchers("/api/notification-entitlements/**", "/api/v1/notification-entitlements/**").authenticated()
                        .requestMatchers("/api/subscription-projections/**", "/api/v1/subscription-projections/**").authenticated()
                        .requestMatchers("/api/notification-decisions/**", "/api/v1/notification-decisions/**").authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(deprecationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(internalAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
