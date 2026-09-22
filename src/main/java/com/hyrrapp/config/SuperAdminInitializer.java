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
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Value("${hyrrapp.super-admin.email:superadmin@hyrrapp.com}")
    private String superAdminEmail;

    @Value("${hyrrapp.super-admin.password:SuperAdmin@12345}")
    private String superAdminPassword;

    @Value("${hyrrapp.super-admin.name:System Super Admin}")
    private String superAdminName;

    @Override
    public void run(String... args) {
        try {
            jdbcTemplate.execute("ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check");
            jdbcTemplate.execute("ALTER TABLE email_messages DROP CONSTRAINT IF EXISTS email_messages_email_type_check");
            jdbcTemplate.execute("ALTER TABLE company_invitations DROP CONSTRAINT IF EXISTS company_invitations_role_check");
            jdbcTemplate.execute("ALTER TABLE company_members DROP CONSTRAINT IF EXISTS company_members_role_check");
            jdbcTemplate.execute("ALTER TABLE automation_executions DROP CONSTRAINT IF EXISTS automation_executions_action_type_check");
            jdbcTemplate.execute("ALTER TABLE automation_executions DROP CONSTRAINT IF EXISTS automation_executions_status_check");
            jdbcTemplate.execute("ALTER TABLE automation_rules DROP CONSTRAINT IF EXISTS automation_rules_action_type_check");
            jdbcTemplate.execute("ALTER TABLE automation_rules DROP CONSTRAINT IF EXISTS automation_rules_event_type_check");
            jdbcTemplate.execute("UPDATE users SET two_factor_enabled = false WHERE two_factor_enabled IS TRUE");
            log.info("Reset default two_factor_enabled to false for existing users.");
        } catch (Exception e) {
            log.debug("Could not drop enum check constraints: {}", e.getMessage());
        }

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
