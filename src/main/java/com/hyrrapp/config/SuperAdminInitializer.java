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

    @Value("${hyrrapp.admin.email:${ADMIN_EMAIL:}}")
    private String superAdminEmail;

    @Value("${hyrrapp.admin.password:${ADMIN_PASSWORD:}}")
    private String superAdminPassword;

    @Value("${hyrrapp.admin.name:${ADMIN_NAME:System Admin}}")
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
            jdbcTemplate.execute("ALTER TABLE verification_stages DROP CONSTRAINT IF EXISTS verification_stages_stage_type_check");
            jdbcTemplate.execute("ALTER TABLE verification_stages DROP CONSTRAINT IF EXISTS verification_stages_status_check");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases DROP CONSTRAINT IF EXISTS company_verification_cases_current_stage_check");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases DROP CONSTRAINT IF EXISTS company_verification_cases_status_check");
            jdbcTemplate.execute("ALTER TABLE verification_documents DROP CONSTRAINT IF EXISTS verification_documents_document_type_check");
            jdbcTemplate.execute("ALTER TABLE verification_documents DROP CONSTRAINT IF EXISTS verification_documents_status_check");
            jdbcTemplate.execute("ALTER TABLE verification_reviews DROP CONSTRAINT IF EXISTS verification_reviews_decision_check");
            jdbcTemplate.execute("ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_related_resource_type_check");
            jdbcTemplate.execute("ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check");
            jdbcTemplate.execute("ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_status_check");
            jdbcTemplate.execute("DO $$ BEGIN IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'verification_documents' AND column_name = 'file_data' AND data_type != 'bytea') THEN ALTER TABLE verification_documents DROP COLUMN file_data; ALTER TABLE verification_documents ADD COLUMN file_data BYTEA; END IF; END $$;");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS assigned_reviewer_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS workflow_version_id BIGINT");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS decision_reason TEXT");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS final_decision_at TIMESTAMP WITHOUT TIME ZONE");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP WITHOUT TIME ZONE");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_by VARCHAR(100)");
            jdbcTemplate.execute("ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS reopened_reason TEXT");
            jdbcTemplate.execute("ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS stage_key VARCHAR(64)");
            jdbcTemplate.execute("ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS stage_name VARCHAR(255)");
            jdbcTemplate.execute("ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS is_mandatory BOOLEAN DEFAULT TRUE");
            jdbcTemplate.execute("ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS is_applicable BOOLEAN DEFAULT TRUE");
            jdbcTemplate.execute("ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS applicability_reason VARCHAR(255)");
            jdbcTemplate.execute("ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS stage_data TEXT");
            jdbcTemplate.execute("ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS version_number INTEGER NOT NULL DEFAULT 1");
            jdbcTemplate.execute("ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS parent_document_id BIGINT");
            jdbcTemplate.execute("ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS evidence_category VARCHAR(60)");
            jdbcTemplate.execute("ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS validation_status VARCHAR(50) DEFAULT 'PENDING'");
            jdbcTemplate.execute("ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS is_archived BOOLEAN DEFAULT FALSE");
            jdbcTemplate.execute("ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS actor_id BIGINT");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS actor_type VARCHAR(50)");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS previous_status VARCHAR(50)");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS new_status VARCHAR(50)");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS reason TEXT");
            jdbcTemplate.execute("ALTER TABLE verification_audit_events ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(100)");
            jdbcTemplate.execute("ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT");
            jdbcTemplate.execute("ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS stage_key VARCHAR(64)");
            jdbcTemplate.execute("ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS decision_type VARCHAR(50)");
            jdbcTemplate.execute("ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS internal_notes TEXT");
            jdbcTemplate.execute("ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS applicant_feedback TEXT");
            jdbcTemplate.execute("ALTER TABLE verification_reviews ADD COLUMN IF NOT EXISTS associated_evidence_ids VARCHAR(255)");
            jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS company_registration_email_verifications (id BIGSERIAL PRIMARY KEY, email VARCHAR(150) NOT NULL, email_hash VARCHAR(64) NOT NULL, otp_hash VARCHAR(64) NOT NULL, status VARCHAR(30) NOT NULL DEFAULT 'PENDING', verification_method VARCHAR(30) NOT NULL DEFAULT 'EMAIL_OTP', verification_session_token VARCHAR(100), attempt_count INTEGER NOT NULL DEFAULT 0, resend_count INTEGER NOT NULL DEFAULT 0, last_resend_at TIMESTAMP WITHOUT TIME ZONE, verified_at TIMESTAMP WITHOUT TIME ZONE, expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL, created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP, version BIGINT NOT NULL DEFAULT 0)");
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
