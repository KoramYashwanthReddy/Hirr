package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.UpdateUserRequest;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.hyrrapp.modules.user.service.UserService;
import com.hyrrapp.modules.auth.entity.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final jakarta.persistence.EntityManager entityManager;
    private final RefreshTokenService refreshTokenService;
    private final DeviceTrustService deviceTrustService;
    private final AuthSecurityAuditLogger authSecurityAuditLogger;

    @org.springframework.beans.factory.annotation.Autowired
    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           jakarta.persistence.EntityManager entityManager,
                           RefreshTokenService refreshTokenService,
                           DeviceTrustService deviceTrustService,
                           AuthSecurityAuditLogger authSecurityAuditLogger) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
        this.refreshTokenService = refreshTokenService;
        this.deviceTrustService = deviceTrustService;
        this.authSecurityAuditLogger = authSecurityAuditLogger;
    }

    /** Compatibility constructor for existing isolated service fixtures. */
    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           jakarta.persistence.EntityManager entityManager) {
        this(userRepository, passwordEncoder, entityManager, null, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserProfileRepository userProfileRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUserProfile(String email) {
        String normalizedEmail = normalizeEmail(email);
        User user = findUserByNormalizedEmail(normalizedEmail);
        return UserResponse.fromEntity(user);
    }

    @Override
    @Transactional
    public UserResponse updateCurrentUserProfile(String currentEmail, UpdateUserRequest request) {
        String normalizedCurrentEmail = normalizeEmail(currentEmail);
        User user = findUserByNormalizedEmail(normalizedCurrentEmail);

        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String normalizedNewEmail = normalizeEmail(request.getEmail());
            if (!normalizedCurrentEmail.equalsIgnoreCase(normalizedNewEmail)) {
                if (userRepository.existsByEmail(normalizedNewEmail)) {
                    throw new DuplicateResourceException("User with email '" + normalizedNewEmail + "' already exists");
                }
                user.setEmail(normalizedNewEmail);
            }
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getFirstName() != null) {
            user.setFirstName(request.getFirstName().trim());
        }
        if (request.getLastName() != null) {
            user.setLastName(request.getLastName().trim());
        }
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone().trim());
        }
        if (request.getBio() != null) {
            user.setBio(request.getBio().trim());
        }
        if (request.getTitle() != null) {
            user.setTitle(request.getTitle().trim());
        }
        if (request.getDepartment() != null) {
            user.setDepartment(request.getDepartment().trim());
        }
        if (request.getWorkLocation() != null) {
            user.setWorkLocation(request.getWorkLocation().trim());
        }
        if (request.getTimezone() != null) {
            user.setTimezone(request.getTimezone().trim());
        }
        if (request.getEmployeeId() != null) {
            user.setEmployeeId(request.getEmployeeId().trim());
        }

        User updatedUser = userRepository.save(user);
        log.info("User profile updated for ID: {}, email: {}", updatedUser.getId(), updatedUser.getEmail());

        if (userProfileRepository != null) {
            userProfileRepository.findByUserId(updatedUser.getId()).ifPresent(profile -> {
                if (request.getFirstName() != null) profile.setFirstName(updatedUser.getFirstName());
                if (request.getLastName() != null) profile.setLastName(updatedUser.getLastName());
                if (request.getPhone() != null) profile.setPhone(updatedUser.getPhone());
                if (request.getBio() != null) profile.setAboutSummary(updatedUser.getBio());
                if (request.getTitle() != null) profile.setHeadline(updatedUser.getTitle());
                if (request.getWorkLocation() != null) profile.setCity(updatedUser.getWorkLocation());
                userProfileRepository.save(profile);
            });
        }

        return UserResponse.fromEntity(updatedUser);
    }

    @Override
    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        String normalizedEmail = normalizeEmail(email);
        User user = findUserByNormalizedEmail(normalizedEmail);
        user = userRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
        entityManager.refresh(user, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadRequestException("Invalid current password");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BadRequestException("New password cannot be the same as the current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setCredentialVersion(user.getCredentialVersion() + 1);
        userRepository.save(user);
        if (refreshTokenService != null) {
            refreshTokenService.revokeAllUserTokens(user.getId(), "PASSWORD_CHANGED");
        }
        if (deviceTrustService != null) {
            deviceTrustService.revokeAllForUser(user.getId());
        }
        if (authSecurityAuditLogger != null) {
            authSecurityAuditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.PASSWORD_CHANGED,
                    user.getEmail(),
                    AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "User changed account password; existing sessions and trusted devices revoked",
                    null
            );
        }
        log.info("Password changed successfully for user ID: {}", user.getId());

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        user.getId(),
                        user.getEmail(),
                        user.getId(),
                        user.getEmail(),
                        "PASSWORD_CHANGED",
                        "User changed account password"
                );
            } catch (Exception e) {
                log.warn("Failed to audit password change for user {}: {}", user.getId(), e.getMessage());
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getAllUsers(Pageable pageable) {
        Pageable resolvedPageable = pageable;
        if (pageable.getSort().isUnsorted()) {
            resolvedPageable = PageRequest.of(
                    pageable.getPageNumber(),
                    pageable.getPageSize(),
                    Sort.by(Sort.Direction.DESC, "createdAt")
            );
        }

        Page<User> usersPage = userRepository.findAll(resolvedPageable);
        return PageResponse.of(usersPage, UserResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        return UserResponse.fromEntity(user);
    }

    @Override
    @Transactional
    public UserResponse updateUserStatus(Long targetUserId, UpdateUserStatusRequest request, String currentAdminEmail) {
        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        String normalizedAdminEmail = normalizeEmail(currentAdminEmail);
        User currentAdmin = findAdminUser(normalizedAdminEmail);

        if (currentAdmin != null && currentAdmin.getId().equals(targetUserId) && Boolean.FALSE.equals(request.getActive())) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        targetUser.setActive(request.getActive());
        User updatedUser = userRepository.save(targetUser);
        log.info("Admin {} updated status of user ID: {} to active={}", currentAdmin != null ? currentAdmin.getEmail() : currentAdminEmail, targetUserId, request.getActive());

        return UserResponse.fromEntity(updatedUser);
    }

    @Override
    @Transactional
    public void deleteUser(Long targetUserId, String currentAdminEmail) {
        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        String normalizedAdminEmail = normalizeEmail(currentAdminEmail);
        User currentAdmin = findAdminUser(normalizedAdminEmail);

        if (currentAdmin != null && currentAdmin.getId().equals(targetUserId)) {
            throw new BadRequestException("You cannot delete your own account");
        }

        targetUser.setDeleted(true);
        targetUser.setActive(false);
        targetUser.setDeletedAt(java.time.LocalDateTime.now());
        userRepository.save(targetUser);

        log.info("Admin {} moved user ID: {} to deleted pool", currentAdmin != null ? currentAdmin.getEmail() : currentAdminEmail, targetUserId);
    }

    @Override
    @Transactional
    public UserResponse restoreUser(Long targetUserId, String currentAdminEmail) {
        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        targetUser.setDeleted(false);
        targetUser.setActive(true);
        targetUser.setDeletedAt(null);
        User restored = userRepository.save(targetUser);

        log.info("Admin {} restored user ID: {} from deleted pool", currentAdminEmail, targetUserId);
        return UserResponse.fromEntity(restored);
    }

    @Override
    @Transactional
    public void purgeUser(Long targetUserId, String currentAdminEmail) {
        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        String normalizedAdminEmail = normalizeEmail(currentAdminEmail);
        User currentAdmin = findAdminUser(normalizedAdminEmail);

        if (currentAdmin != null && currentAdmin.getId().equals(targetUserId)) {
            throw new BadRequestException("You cannot purge your own account");
        }

        if (targetUser.getRole() == Role.SUPER_ADMIN && targetUser.isActive()) {
            long activeSuperAdmins = userRepository.countByRoleAndActive(Role.SUPER_ADMIN, true);
            if (activeSuperAdmins <= 1) {
                throw new BadRequestException("Cannot purge the last active SUPER_ADMIN account");
            }
        }

        String targetEmail = targetUser.getEmail();

        try {
            entityManager.flush();
        } catch (Exception e) {
            log.debug("Pre-purge flush warning: {}", e.getMessage());
        }
        entityManager.clear();

        purgeUserNative(targetUserId, targetEmail);
        log.info("Admin {} permanently purged user ID: {}", currentAdmin != null ? currentAdmin.getEmail() : currentAdminEmail, targetUserId);
    }

    private void purgeUserNative(Long userId, String userEmail) {
        String normalizedEmail = userEmail != null ? userEmail.trim().toLowerCase() : "";

        String[] nativeQueries = new String[] {
            // 1. Job Preference element collections
            "DELETE FROM user_preferred_job_titles WHERE job_preference_id IN (SELECT id FROM user_job_preferences WHERE user_id = :id)",
            "DELETE FROM user_preferred_work_modes WHERE job_preference_id IN (SELECT id FROM user_job_preferences WHERE user_id = :id)",
            "DELETE FROM user_preferred_locations WHERE job_preference_id IN (SELECT id FROM user_job_preferences WHERE user_id = :id)",
            "DELETE FROM user_preferred_employment_types WHERE job_preference_id IN (SELECT id FROM user_job_preferences WHERE user_id = :id)",

            // 2. Resume & document stagings (MUST precede user_documents)
            "DELETE FROM resume_extraction_stagings WHERE candidate_id = :id OR approved_by_id = :id OR reviewed_by_id = :id OR document_id IN (SELECT id FROM user_documents WHERE user_id = :id)",
            "DELETE FROM resume_versions WHERE candidate_id = :id",

            // 3. User profile sub-entities & Job Alerts
            "DELETE FROM job_alert_deliveries WHERE user_id = :id OR alert_id IN (SELECT id FROM job_alerts WHERE user_id = :id)",
            "DELETE FROM job_alerts WHERE user_id = :id",
            "DELETE FROM user_documents WHERE user_id = :id",
            "DELETE FROM individual_poster_verifications WHERE user_id = :id",
            "DELETE FROM auth_refresh_tokens WHERE user_id = :id",
            "DELETE FROM user_job_preferences WHERE user_id = :id",
            "DELETE FROM user_profiles WHERE user_id = :id",
            "DELETE FROM user_skills WHERE user_id = :id",
            "DELETE FROM user_experience_profiles WHERE user_id = :id",
            "DELETE FROM user_career_goals WHERE user_id = :id",
            "DELETE FROM user_onboarding_progress WHERE user_id = :id",
            "DELETE FROM user_preferences WHERE user_id = :id",
            "DELETE FROM user_search_histories WHERE user_id = :id",
            "DELETE FROM user_recent_searches WHERE user_id = :id",
            "DELETE FROM user_educations WHERE user_id = :id",
            "DELETE FROM user_experiences WHERE user_id = :id",
            "DELETE FROM user_certifications WHERE user_id = :id",
            "DELETE FROM user_projects WHERE user_id = :id",
            "DELETE FROM user_career_breaks WHERE user_id = :id",
            "DELETE FROM user_causes WHERE user_id = :id",
            "DELETE FROM user_courses WHERE user_id = :id",
            "DELETE FROM user_honors WHERE user_id = :id",
            "DELETE FROM user_organizations WHERE user_id = :id",
            "DELETE FROM user_patents WHERE user_id = :id",
            "DELETE FROM user_publications WHERE user_id = :id",
            "DELETE FROM user_test_scores WHERE user_id = :id",
            "DELETE FROM user_volunteers WHERE user_id = :id",
            "DELETE FROM user_working_hours WHERE user_id = :id",
            "DELETE FROM user_availability_exceptions WHERE user_id = :id",
            "DELETE FROM user_correction_requests WHERE user_id = :id",
            "DELETE FROM user_data_export_requests WHERE user_id = :id",
            "DELETE FROM user_deletion_requests WHERE user_id = :id",
            "DELETE FROM user_profile_views WHERE viewed_user_id = :id OR viewer_user_id = :id",
            "DELETE FROM user_saved_jobs WHERE user_id = :id",
            "DELETE FROM user_interest_profiles WHERE user_id = :id",
            "DELETE FROM user_learning_objectives WHERE user_id = :id",
            "DELETE FROM user_profile_metric_snapshots WHERE user_id = :id",
            "DELETE FROM user_profile_privacies WHERE user_id = :id",
            "DELETE FROM user_profile_recommendation_states WHERE user_id = :id",
            "DELETE FROM user_recommendation_preferences WHERE user_id = :id",
            "DELETE FROM user_consents WHERE user_id = :id",
            "DELETE FROM user_consent_history WHERE user_id = :id",
            "DELETE FROM job_stars WHERE user_id = :id",
            "DELETE FROM job_collections WHERE user_id = :id",
            "DELETE FROM job_feedbacks WHERE user_id = :id",
            "DELETE FROM job_posting_quotas WHERE user_id = :id",
            "DELETE FROM job_promotions WHERE user_id = :id",
            "DELETE FROM job_quota_usage_ledger WHERE user_id = :id",

            // 4. Notifications & Notification Preferences
            "DELETE FROM notifications WHERE user_id = :id",
            "DELETE FROM notification_preferences WHERE user_id = :id",

            // 5. External Accounts, Calendar Connections & OAuth
            "DELETE FROM external_identities WHERE user_id = :id",
            "DELETE FROM oauth_states WHERE user_id = :id",
            "DELETE FROM email_messages WHERE user_id = :id",
            "DELETE FROM automation_executions WHERE user_id = :id",
            "DELETE FROM outbox_events WHERE user_id = :id",

            // 6. Applications, Interviews & Calendar Events
            "DELETE FROM external_calendar_events WHERE user_id = :id OR interview_id IN (SELECT i.id FROM interviews i JOIN job_applications ja ON i.application_id = ja.id WHERE ja.user_id = :id)",
            "DELETE FROM calendar_connections WHERE user_id = :id",
            "DELETE FROM interview_evaluations WHERE interviewer_id = :id OR interview_id IN (SELECT i.id FROM interviews i JOIN job_applications ja ON i.application_id = ja.id WHERE ja.user_id = :id)",
            "DELETE FROM interview_status_history WHERE changed_by_user_id = :id OR interview_id IN (SELECT i.id FROM interviews i JOIN job_applications ja ON i.application_id = ja.id WHERE ja.user_id = :id)",
            "UPDATE interviews SET interviewer_id = NULL WHERE interviewer_id = :id",
            "DELETE FROM interviews WHERE application_id IN (SELECT id FROM job_applications WHERE user_id = :id)",
            "DELETE FROM application_status_history WHERE changed_by_user_id = :id OR application_id IN (SELECT id FROM job_applications WHERE user_id = :id)",
            "DELETE FROM job_applications WHERE user_id = :id",

            // 7. Role activation profiles & Company invitations
            "DELETE FROM role_activation_profiles WHERE user_id = :id OR invitation_id IN (SELECT id FROM company_invitations WHERE invited_by_user_id = :id OR LOWER(email) = :email)",
            "DELETE FROM company_invitations WHERE invited_by_user_id = :id OR LOWER(email) = :email",

            // 7b. Company references & memberships
            "UPDATE companies SET members_count = GREATEST(0, members_count - 1) WHERE id IN (SELECT company_id FROM company_members WHERE user_id = :id)",
            "UPDATE company_members SET invited_by_user_id = NULL WHERE invited_by_user_id = :id",
            "UPDATE company_members SET removed_by_user_id = NULL WHERE removed_by_user_id = :id",
            "DELETE FROM company_members WHERE user_id = :id",
            "UPDATE departments SET department_head_id = NULL WHERE department_head_id = :id",
            "UPDATE departments SET secondary_head_id = NULL WHERE secondary_head_id = :id",
            "UPDATE company_verifications SET reviewed_by_user_id = NULL WHERE reviewed_by_user_id = :id",
            "UPDATE company_activity_logs SET actor_id = NULL WHERE actor_id = :id",
            "DELETE FROM company_ownership_transfers WHERE current_owner_id = :id OR proposed_owner_id = :id",

            // 7c. Company verification cases & review workflows
            "DELETE FROM verification_message_read_states WHERE user_id = :id OR conversation_id IN (SELECT id FROM verification_conversations WHERE created_by_user_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id))",
            "DELETE FROM verification_messages WHERE sender_user_id = :id OR conversation_id IN (SELECT id FROM verification_conversations WHERE created_by_user_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id))",
            "DELETE FROM verification_conversations WHERE created_by_user_id = :id OR assigned_reviewer_user_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_change_requests WHERE requested_by_user_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_reviews WHERE reviewer_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_documents WHERE uploaded_by_user_id = :id OR reviewed_by_user_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_stages WHERE reviewed_by_user_id = :id OR verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_audit_events WHERE verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_signals WHERE verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_case_sla_trackers WHERE verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM verification_escalation_history WHERE verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM company_verification_sync_events WHERE case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id)",
            "DELETE FROM company_duplicate_investigations WHERE verification_case_id IN (SELECT id FROM company_verification_cases WHERE owner_user_id = :id) OR assigned_reviewer_id = :id OR resolved_by_id = :id",
            "UPDATE company_verification_cases SET assigned_reviewer_user_id = NULL WHERE assigned_reviewer_user_id = :id",
            "DELETE FROM company_verification_cases WHERE owner_user_id = :id",
            "DELETE FROM company_registration_drafts WHERE user_id = :id",

            // 7d. Candidate Planner, Reusable Answers, Resumes & Integrations
            "DELETE FROM candidate_cover_letters WHERE user_id = :id",
            "DELETE FROM candidate_reusable_answers WHERE user_id = :id",
            "DELETE FROM candidate_application_priorities WHERE user_id = :id",
            "DELETE FROM candidate_planner_tasks WHERE user_id = :id",
            "DELETE FROM candidate_planner_reminders WHERE user_id = :id",
            "DELETE FROM candidate_analytics_preferences WHERE user_id = :id",
            "DELETE FROM integration_instances WHERE user_id = :id",

            // 7e. Recruitment Offers, Hiring Decisions, Screenings, Pre-hire & Talent Pools
            "DELETE FROM pre_hire_evidence_submissions WHERE candidate_id = :id",
            "DELETE FROM pre_hire_verification_cases WHERE candidate_id = :id OR reviewer_user_id = :id OR waived_by_user_id = :id",
            "DELETE FROM final_hiring_confirmations WHERE candidate_id = :id OR confirmed_by_user_id = :id",
            "DELETE FROM pre_hire_workflows WHERE candidate_id = :id OR confirmed_by_user_id = :id",
            "DELETE FROM offer_delivery_attempts WHERE candidate_id = :id OR initiated_by_user_id = :id",
            "DELETE FROM offer_negotiations WHERE submitted_by_user_id = :id OR reviewed_by_user_id = :id",
            "DELETE FROM job_offer_actions WHERE actor_id = :id",
            "DELETE FROM job_offers WHERE candidate_id = :id OR created_by_user_id = :id OR approver_id = :id OR submitted_by_user_id = :id OR withdrawn_by_user_id = :id OR extended_by_user_id = :id",
            "DELETE FROM hiring_decision_actions WHERE actor_id = :id",
            "DELETE FROM hiring_decisions WHERE decision_maker_id = :id OR approver_id = :id OR override_actor_id = :id OR submitted_by_user_id = :id",
            "DELETE FROM application_screening_assessments WHERE reviewer_id = :id OR second_reviewer_id = :id",
            "DELETE FROM recruitment_communication_delivery_attempts WHERE actor_user_id = :id",
            "DELETE FROM recruitment_communications WHERE candidate_id = :id OR sender_user_id = :id OR recipient_user_id = :id",
            "DELETE FROM recruitment_task_assignments WHERE assignee_id = :id OR assigned_by_user_id = :id",
            "DELETE FROM recruiter_candidate_notes WHERE author_user_id = :id OR candidate_user_id = :id",
            "DELETE FROM talent_pool_activity_logs WHERE actor_user_id = :id",
            "DELETE FROM saved_candidate_cohorts WHERE created_by_user_id = :id",
            "DELETE FROM talent_pool_members WHERE candidate_user_id = :id OR added_by_user_id = :id OR removed_by_user_id = :id",
            "DELETE FROM talent_pools WHERE created_by_user_id = :id",
            "DELETE FROM calibration_action_items WHERE assigned_to_user_id = :id OR created_by_user_id = :id",
            "DELETE FROM calibration_discussion_comments WHERE author_user_id = :id",
            "DELETE FROM calibration_discussion_topics WHERE created_by_user_id = :id OR resolved_by_user_id = :id",
            "DELETE FROM calibration_consensus_history WHERE actor_user_id = :id",
            "UPDATE hiring_calibration_workspaces SET consensus_recorded_by_user_id = NULL WHERE consensus_recorded_by_user_id = :id",
            "DELETE FROM calendar_event_reschedule_history WHERE rescheduled_by_user_id = :id",
            "DELETE FROM event_attendance_history WHERE changed_by_user_id = :id",
            "DELETE FROM calendar_permissions WHERE user_id = :id OR granted_by_user_id = :id",
            "DELETE FROM calendar_events WHERE created_by_user_id = :id",
            "DELETE FROM billing_ownership_transfers WHERE current_owner_user_id = :id OR target_owner_user_id = :id",
            "DELETE FROM company_seat_allocation_history WHERE actor_id = :id",
            "DELETE FROM company_seat_allocations WHERE user_id = :id OR allocated_by_user_id = :id OR released_by_user_id = :id",
            "DELETE FROM billing_permission_audit_logs WHERE actor_id = :id",
            "DELETE FROM billing_permission_assignments WHERE user_id = :id OR granted_by_user_id = :id OR revoked_by_user_id = :id",

            // 8. Audit logs, Moderation & Communications
            "UPDATE super_admin_audit_logs SET target_id = NULL WHERE target_id = :id",
            "UPDATE super_admin_audit_logs SET actor_id = NULL WHERE actor_id = :id",
            "DELETE FROM moderation_reports WHERE target_id = :id OR LOWER(target_email) = :email OR LOWER(reporter) = :email",
            "DELETE FROM communication_messages WHERE LOWER(email) = :email",
            "DELETE FROM api_idempotency_records WHERE LOWER(actor_email) = :email",

            // 9. Delete user record
            "DELETE FROM users WHERE id = :id"
        };

        Set<String> existingTables = new HashSet<>();
        try {
            @SuppressWarnings("unchecked")
            List<String> list = entityManager.createNativeQuery(
                "SELECT LOWER(table_name) FROM information_schema.tables WHERE table_schema IN ('public', current_schema())"
            ).getResultList();
            if (list != null) {
                existingTables.addAll(list);
            }
        } catch (Exception ex) {
            log.warn("Could not query information_schema.tables for purge user validation: {}", ex.getMessage());
        }

        java.util.regex.Pattern tablePattern = java.util.regex.Pattern.compile("(?i)(?:from|join|update)\\s+([a-zA-Z0-9_]+)");

        for (String sql : nativeQueries) {
            if (!existingTables.isEmpty()) {
                boolean allTablesExist = true;
                java.util.regex.Matcher m = tablePattern.matcher(sql);
                while (m.find()) {
                    String refTable = m.group(1).toLowerCase();
                    if (!refTable.equals("select") && !existingTables.contains(refTable)) {
                        log.debug("Skipping purge query because table '{}' does not exist in database: {}", refTable, sql);
                        allTablesExist = false;
                        break;
                    }
                }
                if (!allTablesExist) {
                    continue;
                }
            }

            try {
                jakarta.persistence.Query query = entityManager.createNativeQuery(sql);
                if (sql.contains(":id")) {
                    query.setParameter("id", userId);
                }
                if (sql.contains(":email")) {
                    query.setParameter("email", normalizedEmail);
                }
                query.executeUpdate();
            } catch (Exception e) {
                log.warn("Purge user statement failed for SQL [{}]: {}", sql, e.getMessage());
                throw e;
            }
        }

        // Dynamic Safety Net Sweep: nullify or delete any remaining foreign keys pointing to users(id)
        try {
            @SuppressWarnings("unchecked")
            List<Object[]> remainingFks = entityManager.createNativeQuery(
                "SELECT tc.table_name, kcu.column_name, c.is_nullable " +
                "FROM information_schema.table_constraints tc " +
                "JOIN information_schema.key_column_usage kcu " +
                "  ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema " +
                "JOIN information_schema.constraint_column_usage ccu " +
                "  ON ccu.constraint_name = tc.constraint_name AND ccu.table_schema = tc.table_schema " +
                "JOIN information_schema.columns c " +
                "  ON c.table_schema = kcu.table_schema AND c.table_name = kcu.table_name AND c.column_name = kcu.column_name " +
                "WHERE tc.constraint_type = 'FOREIGN KEY' " +
                "  AND ccu.table_name = 'users' " +
                "  AND ccu.column_name = 'id' " +
                "  AND tc.table_schema IN ('public', current_schema())"
            ).getResultList();

            if (remainingFks != null) {
                for (Object[] row : remainingFks) {
                    String tbl = String.valueOf(row[0]).toLowerCase();
                    String col = String.valueOf(row[1]).toLowerCase();
                    String isNullable = String.valueOf(row[2]);

                    if ("users".equalsIgnoreCase(tbl)) {
                        continue;
                    }

                    if ("YES".equalsIgnoreCase(isNullable)) {
                        try {
                            entityManager.createNativeQuery(
                                "UPDATE " + tbl + " SET " + col + " = NULL WHERE " + col + " = :id"
                            ).setParameter("id", userId).executeUpdate();
                        } catch (Exception ex) {
                            log.debug("Dynamic sweep nullable update notice for {}.{}: {}", tbl, col, ex.getMessage());
                        }
                    } else {
                        try {
                            entityManager.createNativeQuery(
                                "DELETE FROM " + tbl + " WHERE " + col + " = :id"
                            ).setParameter("id", userId).executeUpdate();
                        } catch (Exception ex) {
                            log.debug("Dynamic sweep non-nullable delete notice for {}.{}: {}", tbl, col, ex.getMessage());
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Dynamic sweep check notice: {}", ex.getMessage());
        }

        // Final delete of the user record if still present
        try {
            entityManager.createNativeQuery("DELETE FROM users WHERE id = :id")
                .setParameter("id", userId)
                .executeUpdate();
        } catch (Exception e) {
            log.debug("Final user delete notice: {}", e.getMessage());
        }
    }

    private String normalizeEmail(String email) {
        if (email == null) {
            return "";
        }
        return email.trim().toLowerCase();
    }

    private User findUserByNormalizedEmail(String normalizedEmail) {
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: '" + normalizedEmail + "'"));
    }

    private User findAdminUser(String normalizedEmail) {
        if (normalizedEmail != null && !normalizedEmail.isBlank()) {
            Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
            if (userOpt.isPresent()) {
                return userOpt.get();
            }
        }
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() == Role.SUPER_ADMIN || u.getRole() == Role.ADMIN)
                .findFirst()
                .orElse(null);
    }
}
