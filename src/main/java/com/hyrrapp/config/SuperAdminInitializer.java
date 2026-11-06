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
import org.springframework.util.StringUtils;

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
    public void run(String... args) {
        if (!StringUtils.hasText(superAdminEmail) || !StringUtils.hasText(superAdminPassword)) {
            log.info("Super Admin bootstrap skipped: no super admin credentials configured");
            return;
        }

        String normalizedEmail = superAdminEmail.trim().toLowerCase();

        if (userRepository.existsByRole(Role.SUPER_ADMIN)) {
            log.info("Super Admin user already exists. Skipping bootstrap.");
            return;
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            log.info("User with email '{}' already exists. Promoting to SUPER_ADMIN.", normalizedEmail);
            User existingUser = userRepository.findByEmail(normalizedEmail).orElseThrow();
            existingUser.setRole(Role.SUPER_ADMIN);
            existingUser.setActive(true);
            userRepository.save(existingUser);
            log.info("Successfully promoted existing user to SUPER_ADMIN: {}", normalizedEmail);
            return;
        }

        User superAdminUser = User.builder()
                .name(superAdminName.trim())
                .email(normalizedEmail)
                .password(passwordEncoder.encode(superAdminPassword))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

        userRepository.save(superAdminUser);
        log.info("Successfully bootstrapped initial SUPER_ADMIN user: {}", normalizedEmail);
    }
}
