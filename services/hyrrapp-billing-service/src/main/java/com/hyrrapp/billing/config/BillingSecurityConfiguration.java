package com.hyrrapp.billing.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.billing.security.BillingJwtAuthenticationFilter;
import com.hyrrapp.common.communication.InternalServiceSecurityFilter;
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
public class BillingSecurityConfiguration {

    private final InternalServiceSecurityFilter internalServiceSecurityFilter;
    private final BillingJwtAuthenticationFilter billingJwtAuthenticationFilter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Bean
    public SecurityFilterChain billingSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(objectMapper.writeValueAsString(Map.of(
                                    "success", false,
                                    "error", Map.of(
                                            "code", "UNAUTHORIZED",
                                            "message", "Full authentication is required to access billing resources"
                                    )
                            )));
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write(objectMapper.writeValueAsString(Map.of(
                                    "success", false,
                                    "error", Map.of(
                                            "code", "FORBIDDEN",
                                            "message", "Access denied: insufficient authority or permission"
                                    )
                            )));
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        // Public Actuator endpoints
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // Public Commercial Plan Catalog
                        .requestMatchers(HttpMethod.GET, "/api/v1/billing/plans/**", "/api/billing/plans/**").permitAll()
                        // Payment Webhooks (Authenticity enforced cryptographically by payload signature in controller)
                        .requestMatchers(HttpMethod.POST, "/api/v1/billing/webhook/**", "/api/billing/webhook/**").permitAll()
                        // Internal Microservice-to-Microservice APIs (Protected by InternalServiceSecurityFilter)
                        .requestMatchers("/internal/**").authenticated()
                        // Protected Customer and Company Billing Operations
                        .requestMatchers("/api/v1/billing/**", "/api/billing/**", "/api/subscription/**", "/api/subscriptions/**").authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(internalServiceSecurityFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(billingJwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
