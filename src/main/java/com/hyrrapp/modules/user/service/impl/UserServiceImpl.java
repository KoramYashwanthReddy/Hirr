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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        String normalizedNewEmail = normalizeEmail(request.getEmail());

        User user = findUserByNormalizedEmail(normalizedCurrentEmail);

        if (!normalizedCurrentEmail.equalsIgnoreCase(normalizedNewEmail)) {
            if (userRepository.existsByEmail(normalizedNewEmail)) {
                throw new DuplicateResourceException("User with email '" + normalizedNewEmail + "' already exists");
            }
            user.setEmail(normalizedNewEmail);
        }

        user.setName(request.getName().trim());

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
        User currentAdmin = findUserByNormalizedEmail(normalizedAdminEmail);

        if (currentAdmin.getId().equals(targetUserId) && Boolean.FALSE.equals(request.getActive())) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        targetUser.setActive(request.getActive());
        User updatedUser = userRepository.save(targetUser);
        log.info("Admin {} updated status of user ID: {} to active={}", currentAdmin.getEmail(), targetUserId, request.getActive());

        return UserResponse.fromEntity(updatedUser);
    }

    @Override
    @Transactional
    public void deleteUser(Long targetUserId, String currentAdminEmail) {
        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        String normalizedAdminEmail = normalizeEmail(currentAdminEmail);
        User currentAdmin = findUserByNormalizedEmail(normalizedAdminEmail);

        if (currentAdmin.getId().equals(targetUserId)) {
            throw new BadRequestException("You cannot delete your own account");
        }

        userRepository.delete(targetUser);
        log.info("Admin {} deleted user ID: {}", currentAdmin.getEmail(), targetUserId);
    }

    private String normalizeEmail(String email) {
        if (email == null) {
            return "";
        }
        return email.trim().toLowerCase();
    }

    private User findUserByNormalizedEmail(String normalizedEmail) {
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }
}
