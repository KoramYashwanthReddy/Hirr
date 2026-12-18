package com.hyrrapp.search.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SearchSecurityConfiguration {

    private final SearchJwtAuthenticationFilter jwtFilter;
    private final InternalSearchAuthFilter internalFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/search",
                                "/api/v1/search/jobs",
                                "/api/v1/search/companies",
                                "/api/v1/search/facets",
                                "/api/v1/search/suggestions",
                                "/api/v1/search/autocomplete",
                                "/api/v1/search/popular",
                                "/api/v1/search/query-suggestions"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/search").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/search/candidates")
                        .hasAnyRole("RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "ADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE")
                        .requestMatchers("/api/v1/search/admin/**")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN", "SUPERADMIN")
                        .requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(internalFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
