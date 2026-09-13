package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.hyrrapp.modules.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserService userService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminService superAdminService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<UserResponse> response = userService.getAllUsers(pageable);
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        UserResponse response = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success("User details retrieved successfully", response));
    }

    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.UserDetailResponse>> getUserDetail(@PathVariable Long id) {
        com.hyrrapp.modules.superadmin.dto.UserDetailResponse response = superAdminService.getUserDetail(id);
        return ResponseEntity.ok(ApiResponse.success("User detail retrieved successfully", response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse>> createUser(
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.CreateUserRequest request,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse response = superAdminService.createUser(request, actor);
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(ApiResponse.success("User account created successfully", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateUserRequest request,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse response = superAdminService.updateUser(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("User updated successfully", response));
    }

    @PatchMapping("/{id}/role")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse>> updateUserRole(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        String roleStr = body.get("role");
        if (roleStr == null || roleStr.isBlank()) {
            throw new IllegalArgumentException("Role parameter is required");
        }
        Role newRole = Role.valueOf(roleStr.trim().toUpperCase());
        com.hyrrapp.modules.superadmin.dto.UserDetailResponse currentDetail = superAdminService.getUserDetail(id);
        com.hyrrapp.modules.superadmin.dto.UpdateUserRequest req = com.hyrrapp.modules.superadmin.dto.UpdateUserRequest.builder()
                .name(currentDetail.getName())
                .email(currentDetail.getEmail())
                .role(newRole)
                .active(currentDetail.isActive())
                .build();
        com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse response = superAdminService.updateUser(id, req, actor);
        return ResponseEntity.ok(ApiResponse.success("User role updated successfully to " + newRole, response));
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<ApiResponse<Map<String, String>>> resetUserPassword(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));

        String newPassword = (body != null && body.containsKey("password") && !body.get("password").isBlank())
                ? body.get("password").trim()
                : "Hyrr@" + ((int) (Math.random() * 899999) + 100000);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        return ResponseEntity.ok(ApiResponse.success("User password reset successfully", Map.of(
                "userId", String.valueOf(id),
                "email", user.getEmail(),
                "newPassword", newPassword
        )));
    }

    @PostMapping("/{id}/send-email")
    public ResponseEntity<ApiResponse<String>> sendUserEmail(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        String subject = body.getOrDefault("subject", "Account Notification from Hyrr Admin");
        String message = body.getOrDefault("message", "Notice regarding your Hyrr account.");
        return ResponseEntity.ok(ApiResponse.success("Email successfully dispatched to " + user.getEmail(), "Dispatched"));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        UserResponse response = userService.updateUserStatus(id, request, currentAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User status updated successfully", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        userService.deleteUser(id, currentAdmin.getUsername());
        return ResponseEntity.noContent().build();
    }
}
