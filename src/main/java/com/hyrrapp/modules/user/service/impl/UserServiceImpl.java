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

        userRepository.delete(targetUser);
        log.info("Admin {} permanently purged user ID: {}", currentAdmin != null ? currentAdmin.getEmail() : currentAdminEmail, targetUserId);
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
