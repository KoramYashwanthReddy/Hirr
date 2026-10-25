package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.UpdateUserRequest;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.hyrrapp.modules.user.service.UserService;
import com.hyrrapp.modules.auth.entity.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final jakarta.persistence.EntityManager entityManager;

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

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadRequestException("Invalid current password");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BadRequestException("New password cannot be the same as the current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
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

        if (targetUser.getRole() == Role.SUPER_ADMIN) {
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

            // 2. User profile sub-entities
            "DELETE FROM user_job_preferences WHERE user_id = :id",
            "DELETE FROM user_profiles WHERE user_id = :id",
            "DELETE FROM user_skills WHERE user_id = :id",
            "DELETE FROM user_experience_profiles WHERE user_id = :id",
            "DELETE FROM user_career_goals WHERE user_id = :id",
            "DELETE FROM user_onboarding_progress WHERE user_id = :id",
            "DELETE FROM user_preferences WHERE user_id = :id",

            // 3. Notifications & Notification Preferences
            "DELETE FROM notifications WHERE user_id = :id",
            "DELETE FROM notification_preferences WHERE user_id = :id",

            // 4. External Accounts, Calendar Connections & OAuth
            "DELETE FROM external_identities WHERE user_id = :id",
            "DELETE FROM oauth_states WHERE user_id = :id",
            "DELETE FROM email_messages WHERE user_id = :id",
            "DELETE FROM automation_executions WHERE user_id = :id",
            "DELETE FROM outbox_events WHERE user_id = :id",

            // 5. Applications, Interviews & Calendar Events
            "DELETE FROM external_calendar_events WHERE user_id = :id OR interview_id IN (SELECT i.id FROM interviews i JOIN job_applications ja ON i.application_id = ja.id WHERE ja.user_id = :id)",
            "DELETE FROM calendar_connections WHERE user_id = :id",
            "DELETE FROM interview_evaluations WHERE interviewer_id = :id OR interview_id IN (SELECT i.id FROM interviews i JOIN job_applications ja ON i.application_id = ja.id WHERE ja.user_id = :id)",
            "DELETE FROM interview_status_history WHERE changed_by_user_id = :id OR interview_id IN (SELECT i.id FROM interviews i JOIN job_applications ja ON i.application_id = ja.id WHERE ja.user_id = :id)",
            "UPDATE interviews SET interviewer_id = NULL WHERE interviewer_id = :id",
            "DELETE FROM interviews WHERE application_id IN (SELECT id FROM job_applications WHERE user_id = :id)",
            "DELETE FROM application_status_history WHERE changed_by_user_id = :id OR application_id IN (SELECT id FROM job_applications WHERE user_id = :id)",
            "DELETE FROM job_applications WHERE user_id = :id",

            // 6. Company references & memberships
            "UPDATE companies SET members_count = GREATEST(0, members_count - 1) WHERE id IN (SELECT company_id FROM company_members WHERE user_id = :id)",
            "UPDATE company_members SET invited_by_user_id = NULL WHERE invited_by_user_id = :id",
            "UPDATE company_members SET removed_by_user_id = NULL WHERE removed_by_user_id = :id",
            "DELETE FROM company_members WHERE user_id = :id",
            "DELETE FROM company_invitations WHERE invited_by_user_id = :id OR LOWER(email) = :email",
            "UPDATE company_verifications SET reviewed_by_user_id = NULL WHERE reviewed_by_user_id = :id",
            "UPDATE company_activity_logs SET actor_id = NULL WHERE actor_id = :id",
            "DELETE FROM company_ownership_transfers WHERE current_owner_id = :id OR proposed_owner_id = :id",

            // 7. Audit logs, Moderation & Communications
            "UPDATE super_admin_audit_logs SET target_id = NULL WHERE target_id = :id",
            "UPDATE super_admin_audit_logs SET actor_id = NULL WHERE actor_id = :id",
            "DELETE FROM moderation_reports WHERE target_id = :id OR LOWER(target_email) = :email OR LOWER(reporter) = :email",
            "DELETE FROM communication_messages WHERE LOWER(email) = :email",
            "DELETE FROM api_idempotency_records WHERE LOWER(actor_email) = :email",

            // 8. Delete user record
            "DELETE FROM users WHERE id = :id"
        };

        for (String sql : nativeQueries) {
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
