package com.hyrrapp.config;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${hyrrapp.admin.email:${ADMIN_EMAIL:}}")
    private String superAdminEmail;

    @Value("${hyrrapp.admin.password:${ADMIN_PASSWORD:}}")
    private String superAdminPassword;

    @Value("${hyrrapp.admin.name:${ADMIN_NAME:System Admin}}")
    private String superAdminName;

    @Override
    @Transactional
    public void run(String... args) {
        if (!StringUtils.hasText(superAdminEmail) || !StringUtils.hasText(superAdminPassword)) {
            log.info("Super Admin bootstrap skipped: no super admin credentials configured");
            return;
        }

        String normalizedEmail = superAdminEmail.trim().toLowerCase();
        // Bootstrap is a one-time recovery boundary. Configuration must never
        // silently re-promote an existing identity or restore its credentials.
        if (userRepository.existsByRole(Role.SUPER_ADMIN)) {
            log.info("Super Admin bootstrap skipped: a SUPER_ADMIN already exists");
            return;
        }
        Optional<User> existingUserOpt = userRepository.findByEmail(normalizedEmail);

        if (existingUserOpt.isPresent()) {
            throw new IllegalStateException("Bootstrap identity already exists without SUPER_ADMIN authority");
        }

        String displayName = StringUtils.hasText(superAdminName) ? superAdminName.trim() : "System Admin";
        User superAdminUser = User.builder()
                .name(displayName)
                .email(normalizedEmail)
                .password(passwordEncoder.encode(superAdminPassword))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .status("ACTIVE")
                .build();

        userRepository.save(superAdminUser);
        log.info("Successfully bootstrapped initial SUPER_ADMIN user: {}", normalizedEmail);
    }
}
