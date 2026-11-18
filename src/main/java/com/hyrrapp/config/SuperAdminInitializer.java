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
        Optional<User> existingUserOpt = userRepository.findByEmail(normalizedEmail);

        if (existingUserOpt.isPresent()) {
            User existingUser = existingUserOpt.get();
            boolean updated = false;

            if (existingUser.getRole() != Role.SUPER_ADMIN) {
                existingUser.setRole(Role.SUPER_ADMIN);
                updated = true;
            }
            if (!existingUser.isActive()) {
                existingUser.setActive(true);
                updated = true;
            }
            if (existingUser.isDeleted()) {
                existingUser.setDeleted(false);
                existingUser.setDeletedAt(null);
                updated = true;
            }
            if (!"ACTIVE".equalsIgnoreCase(existingUser.getStatus())) {
                existingUser.setStatus("ACTIVE");
                updated = true;
            }
            if (existingUser.getAccountExpiryDate() != null) {
                existingUser.setAccountExpiryDate(null);
                updated = true;
            }
            if (!passwordEncoder.matches(superAdminPassword, existingUser.getPassword())) {
                existingUser.setPassword(passwordEncoder.encode(superAdminPassword));
                updated = true;
                log.info("Synchronized credentials for configured SUPER_ADMIN user: {}", normalizedEmail);
            }
            if (StringUtils.hasText(superAdminName) && (existingUser.getName() == null || existingUser.getName().isBlank())) {
                existingUser.setName(superAdminName.trim());
                updated = true;
            }
            if (updated) {
                userRepository.save(existingUser);
                log.info("Successfully updated and reconciled SUPER_ADMIN user: {}", normalizedEmail);
            } else {
                log.info("Configured SUPER_ADMIN user '{}' is up-to-date.", normalizedEmail);
            }
            return;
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
