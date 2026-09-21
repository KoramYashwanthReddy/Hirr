package com.hyrrapp.modules.user.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.UpdateUserRequest;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import org.springframework.data.domain.Pageable;

public interface UserService {

    UserResponse getCurrentUserProfile(String email);

    UserResponse updateCurrentUserProfile(String currentEmail, UpdateUserRequest request);

    void changePassword(String email, ChangePasswordRequest request);

    PageResponse<UserResponse> getAllUsers(Pageable pageable);

    UserResponse getUserById(Long id);

    UserResponse updateUserStatus(Long targetUserId, UpdateUserStatusRequest request, String currentAdminEmail);

    void deleteUser(Long targetUserId, String currentAdminEmail);

    UserResponse restoreUser(Long targetUserId, String currentAdminEmail);

    void purgeUser(Long targetUserId, String currentAdminEmail);
}
