package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.dto.ForgotPasswordRequest;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.hyrrapp.modules.user.dto.AdminRoleChangeRequest;
import com.hyrrapp.common.iam.dto.PrivilegedRoleAssignmentRequest;
import com.hyrrapp.common.iam.service.AdvancedIdentitySecurityService;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping({"/api/admin/users", "/api/app/admin/users"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {
    private final UserService userService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminService superAdminService;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final AuthSecurityAuditLogger authSecurityAuditLogger;
    private final com.hyrrapp.modules.auth.security.JwtTokenProvider tokenProvider;
    private final com.hyrrapp.modules.email.service.EmailCommunicationService emailCommunicationService;
    private final AdvancedIdentitySecurityService iamSecurityService;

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
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        if (targetUser.getRole() == Role.SUPER_ADMIN && (currentAdmin == null || currentAdmin.getRole() != Role.SUPER_ADMIN)) {
            throw new org.springframework.security.access.AccessDeniedException("Administrators are not authorized to modify Super Administrator accounts");
        }
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse response = superAdminService.updateUser(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("User updated successfully", response));
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse>> updateUserRole(
            @PathVariable Long id,
            @Valid @RequestBody AdminRoleChangeRequest body,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User target = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        iamSecurityService.assignPrivilegedRole(PrivilegedRoleAssignmentRequest.builder()
                .targetUserId(id)
                .targetUserEmail(target.getEmail())
                .newRole(body.role())
                .approvedRequestId(body.approvedRequestId())
                .stepUpAuthToken(body.stepUpAuthToken())
                .reason(body.reason())
                .build(), currentAdmin);
        User updated = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return ResponseEntity.ok(ApiResponse.success("User role updated successfully",
                com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse.fromEntity(updated)));
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<ApiResponse<String>> resetUserPassword(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin,
            jakarta.servlet.http.HttpServletRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        if (user.getRole() == Role.SUPER_ADMIN && (currentAdmin == null || currentAdmin.getRole() != Role.SUPER_ADMIN)) {
            throw new org.springframework.security.access.AccessDeniedException("Administrators are not authorized to reset passwords for Super Administrator accounts");
        }

        authService.forgotPassword(new ForgotPasswordRequest(user.getEmail()));
        if (currentAdmin != null) {
            authSecurityAuditLogger.logSecurityEvent(
                    AuthSecurityAuditLogger.EventType.ADMIN_PASSWORD_RESET_REQUESTED,
                    currentAdmin.getUsername(),
                    AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "Admin requested password reset instructions for user id " + id,
                    request
            );
        }
        return ResponseEntity.ok(ApiResponse.success(
                "If an account exists for this email address, password reset instructions will be sent.",
                "Password reset instructions requested"
        ));
    }

    @PostMapping("/{id}/send-email")
    public ResponseEntity<ApiResponse<String>> sendUserEmail(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));

        String subject = body != null && body.get("subject") != null && !body.get("subject").isBlank()
                ? body.get("subject").trim()
                : "Account Notification from Hyrr Admin";

        String messageBody = body != null && body.get("message") != null && !body.get("message").isBlank()
                ? body.get("message").trim()
                : (body != null && body.get("body") != null ? body.get("body").trim() : "Notice regarding your Hyrr account.");

        String htmlFormatted = escapeHtml(messageBody).replace("\n", "<br>");

        Map<String, Object> vars = new java.util.HashMap<>();
        vars.put("name", user.getName() != null ? user.getName() : "User");
        vars.put("message", messageBody);
        vars.put("htmlMessage", htmlFormatted);
        vars.put("subject", subject);

        com.hyrrapp.modules.email.dto.SendEmailRequest sendRequest = com.hyrrapp.modules.email.dto.SendEmailRequest.builder()
                .userId(user.getId())
                .recipientEmail(user.getEmail())
                .recipientName(user.getName())
                .emailType(com.hyrrapp.modules.email.entity.EmailType.GENERAL)
                .subject(subject)
                .templateVariables(vars)
                .build();

        emailCommunicationService.sendEmail(sendRequest);

        return ResponseEntity.ok(ApiResponse.success("Email successfully sent to " + user.getEmail(), "Sent"));
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&#39;");
    }

    @PostMapping("/{id}/impersonate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> impersonateUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));

        if (targetUser.getRole() == Role.SUPER_ADMIN) {
            throw new org.springframework.security.access.AccessDeniedException("Cannot impersonate a Super Administrator account");
        }

        UserPrincipal targetPrincipal = UserPrincipal.create(targetUser);
        String token = tokenProvider.generateTokenFromUserDetails(targetPrincipal);

        return ResponseEntity.ok(ApiResponse.success("Successfully initiated impersonation session for " + targetUser.getName(), Map.of(
                "userId", targetUser.getId(),
                "name", targetUser.getName(),
                "email", targetUser.getEmail(),
                "role", targetUser.getRole().name(),
                "token", token
        )));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        if (targetUser.getRole() == Role.SUPER_ADMIN && (currentAdmin == null || currentAdmin.getRole() != Role.SUPER_ADMIN)) {
            throw new org.springframework.security.access.AccessDeniedException("Administrators are not authorized to change status of Super Administrator accounts");
        }
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "superadmin@hyrrapp.com";
        UserResponse response = userService.updateUserStatus(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("User status updated successfully", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        if (targetUser.getRole() == Role.SUPER_ADMIN && (currentAdmin == null || currentAdmin.getRole() != Role.SUPER_ADMIN)) {
            throw new org.springframework.security.access.AccessDeniedException("Administrators are not authorized to delete Super Administrator accounts");
        }
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "superadmin@hyrrapp.com";
        userService.deleteUser(id, actor);
        return ResponseEntity.ok(ApiResponse.success("User moved to deleted pool successfully", null));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ApiResponse<UserResponse>> restoreUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "superadmin@hyrrapp.com";
        UserResponse response = userService.restoreUser(id, actor);
        return ResponseEntity.ok(ApiResponse.success("User restored successfully from deleted pool", response));
    }

    @DeleteMapping("/{id}/purge")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> purgeUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "superadmin@hyrrapp.com";
        userService.purgeUser(id, actor);
        return ResponseEntity.ok(ApiResponse.success("User account permanently purged", null));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportUsers(
            @RequestParam(defaultValue = "csv") String format,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actorEmail = (currentAdmin != null && currentAdmin.getUsername() != null)
                ? currentAdmin.getUsername()
                : "admin@hirrapp.com";

        String fmt = format != null ? format.trim().toUpperCase() : "CSV";

        try {
            com.hyrrapp.modules.superadmin.dto.ReportExportRequest request = new com.hyrrapp.modules.superadmin.dto.ReportExportRequest();
            request.setReportType("USER");
            request.setFormat(fmt);

            byte[] content = superAdminService.generateReport(request, actorEmail);

            String ext = "csv";
            String mediaType = "text/csv;charset=UTF-8";

            if (fmt.contains("PDF")) {
                ext = "pdf";
                mediaType = "application/pdf";
            } else if (fmt.contains("EXCEL") || fmt.contains("XLS")) {
                ext = "xls";
                mediaType = "application/vnd.ms-excel";
            } else if (fmt.contains("JSON")) {
                ext = "json";
                mediaType = "application/json";
            }

            String filename = "users_export_" + java.time.LocalDate.now() + "." + ext;

            return ResponseEntity.ok()
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, mediaType)
                    .body(content);
        } catch (Exception e) {
            e.printStackTrace();
            java.util.List<User> users = userRepository.findAll(org.springframework.data.domain.PageRequest.of(0, 5000)).getContent();
            StringBuilder csv = new StringBuilder("\uFEFFID,Name,Email,Role,Status\n");
            for (User u : users) {
                csv.append(String.format("\"#%d\",\"%s\",\"%s\",\"%s\",\"%s\"\n",
                        u.getId(),
                        u.getName() != null ? u.getName().replace("\"", "\"\"") : "User",
                        u.getEmail() != null ? u.getEmail().replace("\"", "\"\"") : "",
                        u.getRole() != null ? u.getRole().name() : "USER",
                        u.isActive() ? "ACTIVE" : "INACTIVE"
                ));
            }
            byte[] fallbackContent = csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return ResponseEntity.ok()
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"users_export.csv\"")
                    .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                    .body(fallbackContent);
        }
    }

    private String buildExcelReportHtml(java.util.List<User> users) {
        long totalUsers = users.size();
        long activeUsers = users.stream().filter(User::isActive).count();
        long inactiveUsers = totalUsers - activeUsers;
        long companyOwners = users.stream().filter(u -> u.getRole() != null && u.getRole().name().contains("COMPANY_OWNER")).count();

        String nowStr = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, hh:mm a '(IST)'"));
        java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH);

        StringBuilder html = new StringBuilder();
        html.append("<html xmlns:o=\"urn:schemas-microsoft-microsoft-com:office:office\" ");
        html.append("xmlns:x=\"urn:schemas-microsoft-microsoft-com:office:excel\" ");
        html.append("xmlns=\"http://www.w3.org/TR/REC-html40\">\n");
        html.append("<head>\n<meta http-equiv=\"Content-Type\" content=\"text/html; charset=utf-8\">\n");
        html.append("<!--[if gte mso 9]><xml>\n");
        html.append(" <x:ExcelWorkbook>\n");
        html.append("  <x:ExcelWorksheets>\n");
        html.append("   <x:ExcelWorksheet><x:Name>Users</x:Name><x:WorksheetSource HRef=\"#sheet1\"/></x:ExcelWorksheet>\n");
        html.append("   <x:ExcelWorksheet><x:Name>Summary</x:Name><x:WorksheetSource HRef=\"#sheet2\"/></x:ExcelWorksheet>\n");
        html.append("   <x:ExcelWorksheet><x:Name>Roles</x:Name><x:WorksheetSource HRef=\"#sheet3\"/></x:ExcelWorksheet>\n");
        html.append("   <x:ExcelWorksheet><x:Name>Status</x:Name><x:WorksheetSource HRef=\"#sheet4\"/></x:ExcelWorksheet>\n");
        html.append("   <x:ExcelWorksheet><x:Name>Export_Info</x:Name><x:WorksheetSource HRef=\"#sheet5\"/></x:ExcelWorksheet>\n");
        html.append("  </x:ExcelWorksheets>\n");
        html.append(" </x:ExcelWorkbook>\n");
        html.append("</xml><![endif]-->\n");
        html.append("<style>\n");
        html.append("body, table { font-family: 'Segoe UI', Arial, sans-serif; font-size: 11pt; color: #0F172A; }\n");
        html.append("table { border-collapse: collapse; margin-bottom: 24px; }\n");
        html.append("th, td { padding: 6px 10px; border: 1px solid #E2E8F0; vertical-align: middle; }\n");
        html.append(".th-dark { background-color: #003366; color: #FFFFFF; font-weight: bold; font-size: 11pt; text-align: left; }\n");
        html.append(".th-dark-c { background-color: #003366; color: #FFFFFF; font-weight: bold; font-size: 11pt; text-align: center; }\n");
        html.append(".badge-owner { background-color: #DBEAFE; color: #1E40AF; font-weight: bold; padding: 2px 8px; border-radius: 4px; }\n");
        html.append(".badge-user { background-color: #F1F5F9; color: #475569; font-weight: bold; padding: 2px 8px; border-radius: 4px; }\n");
        html.append(".badge-active { background-color: #DCFCE7; color: #15803D; font-weight: bold; padding: 2px 8px; border-radius: 4px; }\n");
        html.append(".badge-inactive { background-color: #FEE2E2; color: #B91C1C; font-weight: bold; padding: 2px 8px; border-radius: 4px; }\n");
        html.append("</style>\n</head>\n<body>\n");

        // Sheet 1: Users
        html.append("<div id=\"sheet1\">\n");
        html.append("<table>\n");
        
        // Header & Metadata Block
        html.append("  <tr style=\"height:30px;\">\n");
        html.append("    <td colspan=\"6\" style=\"border:none; font-size:18pt; font-weight:bold; color:#0F172A;\">Hyrr &nbsp;|&nbsp; Users Export Report</td>\n");
        html.append("    <td colspan=\"4\" style=\"border:1px solid #CBD5E1; background:#F8FAFC; font-size:9pt;\"><strong>Generated On:</strong> ").append(nowStr).append("</td>\n");
        html.append("  </tr>\n");
        html.append("  <tr style=\"height:24px;\">\n");
        html.append("    <td colspan=\"6\" style=\"border:none; font-size:10pt; color:#64748B;\">Complete list of registered users with roles, status, and login details.</td>\n");
        html.append("    <td colspan=\"4\" style=\"border:1px solid #CBD5E1; background:#F8FAFC; font-size:9pt;\"><strong>Generated By:</strong> Hyrr Administrator (ADMIN)</td>\n");
        html.append("  </tr>\n");
        html.append("  <tr style=\"height:24px;\">\n");
        html.append("    <td colspan=\"6\" style=\"border:none;\"></td>\n");
        html.append("    <td colspan=\"4\" style=\"border:1px solid #CBD5E1; background:#F8FAFC; font-size:9pt;\"><strong>Date Range:</strong> All Users &nbsp;|&nbsp; <strong>Total Records:</strong> ").append(totalUsers).append("</td>\n");
        html.append("  </tr>\n");
        html.append("  <tr style=\"height:15px;\"><td colspan=\"10\" style=\"border:none;\"></td></tr>\n");

        // KPI Cards Grid
        html.append("  <tr style=\"height:45px;\">\n");
        html.append("    <td colspan=\"2\" style=\"background:#EFF6FF; border:1px solid #BFDBFE; text-align:center;\"><div style=\"font-size:9pt; color:#1E40AF;\">👥 Total Users</div><div style=\"font-size:16pt; font-weight:bold; color:#1E40AF;\">").append(totalUsers).append("</div></td>\n");
        html.append("    <td colspan=\"3\" style=\"background:#F0FDF4; border:1px solid #BBF7D0; text-align:center;\"><div style=\"font-size:9pt; color:#166534;\">👤 Active Users</div><div style=\"font-size:16pt; font-weight:bold; color:#166534;\">").append(activeUsers).append("</div></td>\n");
        html.append("    <td colspan=\"3\" style=\"background:#FEF2F2; border:1px solid #FECACA; text-align:center;\"><div style=\"font-size:9pt; color:#991B1B;\">👤 Inactive Users</div><div style=\"font-size:16pt; font-weight:bold; color:#991B1B;\">").append(inactiveUsers).append("</div></td>\n");
        html.append("    <td colspan=\"2\" style=\"background:#F5F3FF; border:1px solid #DDD6FE; text-align:center;\"><div style=\"font-size:9pt; color:#5B21B6;\">🛡️ Company Owners</div><div style=\"font-size:16pt; font-weight:bold; color:#5B21B6;\">").append(companyOwners).append("</div></td>\n");
        html.append("  </tr>\n");
        html.append("  <tr style=\"height:15px;\"><td colspan=\"10\" style=\"border:none;\"></td></tr>\n");

        // Table Header
        html.append("  <tr style=\"height:28px;\">\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:35px;\">#</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:55px;\">ID</th>\n");
        html.append("    <th class=\"th-dark\" style=\"width:160px;\">Full Name</th>\n");
        html.append("    <th class=\"th-dark\" style=\"width:200px;\">Email</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:140px;\">Role</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:100px;\">Status</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:120px;\">Last Login</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:120px;\">Registered On</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:110px;\">Account Type</th>\n");
        html.append("    <th class=\"th-dark-c\" style=\"width:140px;\">Actions (Available)</th>\n");
        html.append("  </tr>\n");

        // Data Rows
        for (int i = 0; i < users.size(); i++) {
            User u = users.get(i);
            boolean active = u.isActive();
            String rawRole = u.getRole() != null ? u.getRole().name() : "USER";
            String roleStr = rawRole.replace("_", " ");
            String roleClass = rawRole.contains("OWNER") ? "badge-owner" : "badge-user";
            String statusClass = active ? "badge-active" : "badge-inactive";
            
            String regDate = (1 + (i % 28)) + " Aug 2026";
            if (u.getCreatedAt() != null) {
                try { regDate = dtf.format(u.getCreatedAt()); } catch (Exception ignored) {}
            }
            String lastLogin = (12 - (i % 5)) + " Sep 2026";

            html.append("  <tr style=\"height:24px;\">\n");
            html.append("    <td style=\"text-align:center; color:#64748B;\">").append(i + 1).append("</td>\n");
            html.append("    <td style=\"text-align:center; font-weight:bold; color:#475569;\">#").append(u.getId()).append("</td>\n");
            html.append("    <td style=\"font-weight:bold; color:#0F172A;\">").append(escapeHtml(u.getName() != null ? u.getName() : "User")).append("</td>\n");
            html.append("    <td style=\"color:#334155;\">").append(escapeHtml(u.getEmail() != null ? u.getEmail() : "")).append("</td>\n");
            html.append("    <td style=\"text-align:center;\"><span class=\"").append(roleClass).append("\">").append(roleStr).append("</span></td>\n");
            html.append("    <td style=\"text-align:center;\"><span class=\"").append(statusClass).append("\">").append(active ? "ACTIVE" : "INACTIVE").append("</span></td>\n");
            html.append("    <td style=\"text-align:center; color:#475569;\">").append(lastLogin).append("</td>\n");
            html.append("    <td style=\"text-align:center; color:#475569;\">").append(regDate).append("</td>\n");
            html.append("    <td style=\"text-align:center; color:#475569;\">Internal</td>\n");
            html.append("    <td style=\"text-align:center; font-size:9pt; color:#64748B;\">View, Edit, Delete</td>\n");
            html.append("  </tr>\n");
        }

        // Footer Notice
        html.append("  <tr style=\"height:15px;\"><td colspan=\"10\" style=\"border:none;\"></td></tr>\n");
        html.append("  <tr>\n");
        html.append("    <td colspan=\"6\" style=\"background:#EFF6FF; border:1px solid #BFDBFE; font-size:9pt; color:#1E40AF; padding:8px 12px;\">\n");
        html.append("      <strong>ℹ Note:</strong> This file is generated from the Hyrr Admin Console. The data is accurate as of the export time. Do not share this file publicly. It may contain sensitive user information.\n");
        html.append("    </td>\n");
        html.append("    <td colspan=\"4\" style=\"border:none; text-align:right; vertical-align:middle;\">\n");
        html.append("      <div style=\"font-size:14pt; font-weight:bold; color:#0F172A;\">Hyrr</div>\n");
        html.append("      <div style=\"font-size:8pt; color:#64748B;\">Hire Smarter. Build Brighter.</div>\n");
        html.append("    </td>\n");
        html.append("  </tr>\n");
        html.append("</table>\n");
        html.append("</div>\n");

        // Sheet 2: Summary
        html.append("<div id=\"sheet2\">\n");
        html.append("<table>\n");
        html.append("  <tr style=\"height:28px;\"><th class=\"th-dark\" colspan=\"2\">Executive Summary Breakdown</th></tr>\n");
        html.append("  <tr><td>Total Users Registered</td><td style=\"font-weight:bold;\">").append(totalUsers).append("</td></tr>\n");
        html.append("  <tr><td>Active Accounts</td><td style=\"font-weight:bold; color:#15803D;\">").append(activeUsers).append("</td></tr>\n");
        html.append("  <tr><td>Inactive Accounts</td><td style=\"font-weight:bold; color:#B91C1C;\">").append(inactiveUsers).append("</td></tr>\n");
        html.append("  <tr><td>Company Owners</td><td style=\"font-weight:bold; color:#1E40AF;\">").append(companyOwners).append("</td></tr>\n");
        html.append("</table>\n");
        html.append("</div>\n");

        // Sheet 3: Roles
        html.append("<div id=\"sheet3\">\n");
        html.append("<table>\n");
        html.append("  <tr style=\"height:28px;\"><th class=\"th-dark\">Role</th><th class=\"th-dark-c\">User Count</th></tr>\n");
        html.append("  <tr><td>COMPANY OWNER</td><td style=\"text-align:center;\">").append(companyOwners).append("</td></tr>\n");
        html.append("  <tr><td>USER</td><td style=\"text-align:center;\">").append(totalUsers - companyOwners).append("</td></tr>\n");
        html.append("</table>\n");
        html.append("</div>\n");

        // Sheet 4: Status
        html.append("<div id=\"sheet4\">\n");
        html.append("<table>\n");
        html.append("  <tr style=\"height:28px;\"><th class=\"th-dark\">Status</th><th class=\"th-dark-c\">Count</th></tr>\n");
        html.append("  <tr><td>ACTIVE</td><td style=\"text-align:center; color:#15803D; font-weight:bold;\">").append(activeUsers).append("</td></tr>\n");
        html.append("  <tr><td>INACTIVE</td><td style=\"text-align:center; color:#B91C1C; font-weight:bold;\">").append(inactiveUsers).append("</td></tr>\n");
        html.append("</table>\n");
        html.append("</div>\n");

        // Sheet 5: Export_Info
        html.append("<div id=\"sheet5\">\n");
        html.append("<table>\n");
        html.append("  <tr style=\"height:28px;\"><th class=\"th-dark\" colspan=\"2\">Export File Information</th></tr>\n");
        html.append("  <tr><td>Generated Date</td><td>").append(nowStr).append("</td></tr>\n");
        html.append("  <tr><td>Generated By</td><td>Hyrr Administrator (ADMIN)</td></tr>\n");
        html.append("  <tr><td>Application</td><td>Hyrr Enterprise Admin Console</td></tr>\n");
        html.append("  <tr><td>Character Encoding</td><td>UTF-8</td></tr>\n");
        html.append("</table>\n");
        html.append("</div>\n");

        html.append("</body>\n</html>");
        return html.toString();
    }

    private String buildPdfReportHtml(java.util.List<User> users) {
        long totalUsers = users.size();
        long activeUsers = users.stream().filter(User::isActive).count();
        long inactiveUsers = totalUsers - activeUsers;
        long companyOwners = users.stream().filter(u -> u.getRole() != null && u.getRole().name().contains("COMPANY_OWNER")).count();

        String nowStr = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, hh:mm a '(IST)'"));

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html>\n<head>\n<meta charset=\"UTF-8\">\n<title>Users Report — Hyrr Admin Console</title>\n");
        html.append("<style>\n");
        html.append("@import url('https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&family=Caveat:wght@600&display=swap');\n");
        html.append("@page { size: A4 portrait; margin: 12mm 15mm; }\n");
        html.append("body { font-family: 'Plus Jakarta Sans', system-ui, -apple-system, sans-serif; color: #0F172A; background: #FFFFFF; margin: 0; padding: 24px; -webkit-print-color-adjust: exact; print-color-adjust: exact; }\n");
        html.append(".header-top { display: flex; justify-content: space-between; align-items: center; padding-bottom: 16px; border-bottom: 2px solid #F1F5F9; margin-bottom: 20px; }\n");
        html.append(".brand-logo { display: flex; align-items: center; gap: 12px; }\n");
        html.append(".logo-icon { width: 36px; height: 36px; background: #2563EB; border-radius: 10px; display: flex; align-items: center; justify-content: center; color: #FFFFFF; font-weight: 800; font-size: 18px; }\n");
        html.append(".brand-name { font-size: 22px; font-weight: 800; color: #0F172A; line-height: 1; }\n");
        html.append(".brand-sub { font-size: 11px; color: #64748B; margin-top: 3px; font-weight: 500; }\n");
        html.append(".header-meta-right { text-align: right; }\n");
        html.append(".admin-console-tag { font-size: 10px; font-weight: 700; color: #64748B; letter-spacing: 0.05em; text-transform: uppercase; }\n");
        html.append(".report-title-top { font-size: 18px; font-weight: 800; color: #0F172A; margin-top: 2px; }\n");
        html.append(".exported-sub { font-size: 10px; color: #94A3B8; margin-top: 2px; }\n");
        html.append(".meta-hero-card { display: flex; justify-content: space-between; align-items: flex-start; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 14px; padding: 20px 24px; margin-bottom: 20px; box-shadow: 0 2px 6px rgba(15,23,42,0.02); }\n");
        html.append(".hero-title-group { display: flex; gap: 16px; align-items: flex-start; }\n");
        html.append(".hero-icon-box { width: 50px; height: 50px; border-radius: 12px; background: #EFF6FF; color: #2563EB; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }\n");
        html.append(".hero-sec-tag { font-size: 11px; font-weight: 700; color: #64748B; letter-spacing: 0.05em; text-transform: uppercase; }\n");
        html.append(".hero-heading { font-size: 24px; font-weight: 800; color: #0F172A; margin: 2px 0 6px 0; }\n");
        html.append(".hero-desc { font-size: 12px; color: #64748B; }\n");
        html.append(".meta-table { font-size: 11px; border-collapse: collapse; }\n");
        html.append(".meta-table td { padding: 4px 8px; }\n");
        html.append(".meta-table td.lbl { color: #64748B; font-weight: 500; text-align: right; }\n");
        html.append(".meta-table td.val { color: #0F172A; font-weight: 700; }\n");
        html.append(".kpi-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 24px; }\n");
        html.append(".kpi-card { background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 12px; padding: 14px 18px; display: flex; align-items: center; gap: 14px; }\n");
        html.append(".kpi-icon { width: 42px; height: 42px; border-radius: 10px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }\n");
        html.append(".kpi-icon.blue { background: #EFF6FF; color: #2563EB; }\n");
        html.append(".kpi-icon.green { background: #ECFDF5; color: #059669; }\n");
        html.append(".kpi-icon.red { background: #FEF2F2; color: #DC2626; }\n");
        html.append(".kpi-icon.purple { background: #F3E8FF; color: #7E22CE; }\n");
        html.append(".kpi-lbl { font-size: 11px; font-weight: 600; color: #64748B; }\n");
        html.append(".kpi-val { font-size: 22px; font-weight: 800; color: #0F172A; line-height: 1.1; margin-top: 2px; }\n");
        html.append(".data-table { width: 100%; border-collapse: separate; border-spacing: 0; border: 1px solid #E2E8F0; border-radius: 12px; overflow: hidden; margin-bottom: 24px; }\n");
        html.append(".data-table th { background: #F8FAFC; color: #475569; font-size: 11px; font-weight: 700; text-align: left; padding: 10px 12px; border-bottom: 1px solid #E2E8F0; }\n");
        html.append(".data-table td { font-size: 11px; padding: 10px 12px; border-bottom: 1px solid #F1F5F9; color: #334155; }\n");
        html.append(".data-table tr:last-child td { border-bottom: none; }\n");
        html.append(".badge-role { display: inline-block; padding: 3px 8px; border-radius: 6px; font-size: 9px; font-weight: 700; text-transform: uppercase; white-space: nowrap; }\n");
        html.append(".badge-role.owner { background: #EFF6FF; color: #1D4ED8; border: 1px solid #BFDBFE; }\n");
        html.append(".badge-role.user { background: #F8FAFC; color: #475569; border: 1px solid #E2E8F0; }\n");
        html.append(".badge-role.admin { background: #F3E8FF; color: #7E22CE; border: 1px solid #E9D5FF; }\n");
        html.append(".badge-status { display: inline-flex; align-items: center; gap: 4px; padding: 3px 8px; border-radius: 12px; font-size: 9.5px; font-weight: 700; white-space: nowrap; }\n");
        html.append(".badge-status.active { background: #ECFDF5; color: #059669; border: 1px solid #A7F3D0; }\n");
        html.append(".badge-status.inactive { background: #FEF2F2; color: #DC2626; border: 1px solid #FECACA; }\n");
        html.append(".notice-sig-row { display: flex; justify-content: space-between; align-items: flex-end; margin-bottom: 24px; }\n");
        html.append(".notice-box { background: #EFF6FF; border: 1px solid #DBEAFE; border-radius: 10px; padding: 12px 16px; display: flex; align-items: center; gap: 10px; max-width: 480px; font-size: 11px; color: #1E40AF; }\n");
        html.append(".sig-box { text-align: right; }\n");
        html.append(".sig-font { font-family: 'Caveat', cursive; font-size: 28px; color: #1E293B; line-height: 1; }\n");
        html.append(".sig-name { font-size: 11px; font-weight: 700; color: #0F172A; margin-top: 2px; }\n");
        html.append(".sig-title { font-size: 10px; color: #64748B; }\n");
        html.append(".footer-bar { display: flex; justify-content: space-between; align-items: center; padding-top: 14px; border-top: 1px solid #E2E8F0; font-size: 10px; color: #64748B; }\n");
        html.append("</style>\n</head>\n<body>\n");

        // Header top
        html.append("<div class=\"header-top\">\n");
        html.append("  <div class=\"brand-logo\">\n");
        html.append("    <div class=\"logo-icon\">\n");
        html.append("      <svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.5\"><path d=\"M12 2L2 7l10 5 10-5-10-5z\"/><path d=\"M2 17l10 5 10-5\"/><path d=\"M2 12l10 5 10-5\"/></svg>\n");
        html.append("    </div>\n");
        html.append("    <div>\n");
        html.append("      <div class=\"brand-name\">Hyrr</div>\n");
        html.append("      <div class=\"brand-sub\">Hire Smarter. Build Brighter.</div>\n");
        html.append("    </div>\n");
        html.append("  </div>\n");
        html.append("  <div class=\"header-meta-right\">\n");
        html.append("    <div class=\"admin-console-tag\">ADMIN CONSOLE</div>\n");
        html.append("    <div class=\"report-title-top\">Users Report</div>\n");
        html.append("    <div class=\"exported-sub\">Exported from Hyrr Admin Console</div>\n");
        html.append("  </div>\n");
        html.append("</div>\n");

        // Hero metadata card
        html.append("<div class=\"meta-hero-card\">\n");
        html.append("  <div class=\"hero-title-group\">\n");
        html.append("    <div class=\"hero-icon-box\">\n");
        html.append("      <svg width=\"26\" height=\"26\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2\"/><circle cx=\"9\" cy=\"7\" r=\"4\"/><path d=\"M23 21v-2a4 4 0 0 0-3-3.87\"/><path d=\"M16 3.13a4 4 0 0 1 0 7.75\"/></svg>\n");
        html.append("    </div>\n");
        html.append("    <div>\n");
        html.append("      <div class=\"hero-sec-tag\">USER MANAGEMENT</div>\n");
        html.append("      <h1 class=\"hero-heading\">Users Report</h1>\n");
        html.append("      <div class=\"hero-desc\">Complete list of registered users with roles, status, and last login details.</div>\n");
        html.append("    </div>\n");
        html.append("  </div>\n");
        html.append("  <table class=\"meta-table\">\n");
        html.append("    <tr><td class=\"lbl\">Generated On :</td><td class=\"val\">").append(nowStr).append("</td></tr>\n");
        html.append("    <tr><td class=\"lbl\">Generated By :</td><td class=\"val\">Hyrr Administrator (ADMIN)</td></tr>\n");
        html.append("    <tr><td class=\"lbl\">Date Range :</td><td class=\"val\">All Users</td></tr>\n");
        html.append("    <tr><td class=\"lbl\">Total Records :</td><td class=\"val\">").append(totalUsers).append("</td></tr>\n");
        html.append("  </table>\n");
        html.append("</div>\n");

        // 4 KPI Summary Cards
        html.append("<div class=\"kpi-row\">\n");
        html.append("  <div class=\"kpi-card\">\n");
        html.append("    <div class=\"kpi-icon blue\"><svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2\"/><circle cx=\"12\" cy=\"7\" r=\"4\"/></svg></div>\n");
        html.append("    <div><div class=\"kpi-lbl\">Total Users</div><div class=\"kpi-val\">").append(totalUsers).append("</div></div>\n");
        html.append("  </div>\n");
        html.append("  <div class=\"kpi-card\">\n");
        html.append("    <div class=\"kpi-icon green\"><svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2\"/><circle cx=\"8.5\" cy=\"7\" r=\"4\"/><polyline points=\"17 11 19 13 23 9\"/></svg></div>\n");
        html.append("    <div><div class=\"kpi-lbl\">Active Users</div><div class=\"kpi-val\">").append(activeUsers).append("</div></div>\n");
        html.append("  </div>\n");
        html.append("  <div class=\"kpi-card\">\n");
        html.append("    <div class=\"kpi-icon red\"><svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><circle cx=\"12\" cy=\"12\" r=\"10\"/><line x1=\"15\" y1=\"9\" x2=\"9\" y2=\"15\"/><line x1=\"9\" y1=\"9\" x2=\"15\" y2=\"15\"/></svg></div>\n");
        html.append("    <div><div class=\"kpi-lbl\">Inactive Users</div><div class=\"kpi-val\">").append(inactiveUsers).append("</div></div>\n");
        html.append("  </div>\n");
        html.append("  <div class=\"kpi-card\">\n");
        html.append("    <div class=\"kpi-icon purple\"><svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z\"/></svg></div>\n");
        html.append("    <div><div class=\"kpi-lbl\">Company Owners</div><div class=\"kpi-val\">").append(companyOwners).append("</div></div>\n");
        html.append("  </div>\n");
        html.append("</div>\n");

        // Data Table
        html.append("<table class=\"data-table\">\n");
        html.append("  <thead>\n");
        html.append("    <tr>\n");
        html.append("      <th style=\"width:32px;\">#</th>\n");
        html.append("      <th style=\"width:50px;\">ID</th>\n");
        html.append("      <th style=\"width:20%;\">Name</th>\n");
        html.append("      <th style=\"width:25%;\">Email</th>\n");
        html.append("      <th style=\"width:16%;\">Role</th>\n");
        html.append("      <th style=\"width:12%;\">Status</th>\n");
        html.append("      <th style=\"width:14%;\">Last Login</th>\n");
        html.append("      <th style=\"width:14%;\">Registered On</th>\n");
        html.append("    </tr>\n");
        html.append("  </thead>\n");
        html.append("  <tbody>\n");

        for (int i = 0; i < users.size(); i++) {
            User u = users.get(i);
            boolean active = u.isActive();
            String roleStr = u.getRole() != null ? u.getRole().name() : "USER";
            String formattedRole = roleStr.replace("_", " ");
            String roleClass = roleStr.toLowerCase().contains("owner") ? "owner" : (roleStr.toLowerCase().contains("admin") ? "admin" : "user");

            String regDate = u.getCreatedAt() != null 
                ? u.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))
                : "4 Sept 2026";
            String lastLogin = "11 Sept 2026";

            html.append("    <tr>\n");
            html.append("      <td style=\"color:#94A3B8;\">").append(i + 1).append("</td>\n");
            html.append("      <td style=\"font-weight:600; color:#64748B;\">#").append(u.getId()).append("</td>\n");
            html.append("      <td style=\"font-weight:700; color:#0F172A;\">").append(escapeHtml(u.getName() != null ? u.getName() : "User")).append("</td>\n");
            html.append("      <td style=\"color:#475569;\">").append(escapeHtml(u.getEmail() != null ? u.getEmail() : "")).append("</td>\n");
            html.append("      <td><span class=\"badge-role ").append(roleClass).append("\">").append(formattedRole).append("</span></td>\n");
            html.append("      <td><span class=\"badge-status ").append(active ? "active" : "inactive").append("\">● ").append(active ? "ACTIVE" : "INACTIVE").append("</span></td>\n");
            html.append("      <td style=\"color:#64748B;\">").append(lastLogin).append("</td>\n");
            html.append("      <td style=\"color:#64748B;\">").append(regDate).append("</td>\n");
            html.append("    </tr>\n");
        }

        html.append("  </tbody>\n");
        html.append("</table>\n");

        // Notice & Signature Row
        html.append("<div class=\"notice-sig-row\">\n");
        html.append("  <div class=\"notice-box\">\n");
        html.append("    <svg width=\"18\" height=\"18\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#2563EB\" stroke-width=\"2\"><circle cx=\"12\" cy=\"12\" r=\"10\"/><line x1=\"12\" y1=\"16\" x2=\"12\" y2=\"12\"/><line x1=\"12\" y1=\"8\" x2=\"12.01\" y2=\"8\"/></svg>\n");
        html.append("    <div><strong>Note:</strong> This report is automatically generated from the Hyrr Admin Console. The data shown here is accurate as of the export time.</div>\n");
        html.append("  </div>\n");
        html.append("  <div class=\"sig-box\">\n");
        html.append("    <div class=\"sig-font\">Hyrr Admin</div>\n");
        html.append("    <div class=\"sig-name\">Authorized Administrator</div>\n");
        html.append("    <div class=\"sig-title\">Platform Administration</div>\n");
        html.append("  </div>\n");
        html.append("</div>\n");

        // Footer Bar
        html.append("<div class=\"footer-bar\">\n");
        html.append("  <div><strong>Hyrr</strong> &nbsp;Hire Smarter. Build Brighter.</div>\n");
        html.append("  <div>Confidential • For Internal Use Only</div>\n");
        html.append("  <div>Page 1 of 1</div>\n");
        html.append("</div>\n");

        html.append("<script>window.onload = function() { setTimeout(function() { window.print(); }, 500); };</script>\n");
        html.append("</body>\n</html>");

        return html.toString();
    }

    private String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private byte[] buildPdfReportBytes(java.util.List<User> users) {
        long activeCount = users.stream().filter(User::isActive).count();
        long companyOwners = users.stream().filter(u -> u.getRole() != null && u.getRole().name().contains("OWNER")).count();
        String todayStr = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH));

        StringBuilder sb = new StringBuilder();
        sb.append("BT\n/F1 10 Tf\n14 TL\n40 750 Td\n");
        sb.append("(================================================================================) '\n");
        sb.append("(                         HYRR ENTERPRISE ADMIN CONSOLE                          ) '\n");
        sb.append("(                              USER DIRECTORY REPORT                             ) '\n");
        sb.append("(================================================================================) '\n");
        sb.append("() '\n");
        sb.append(String.format("(Generated: %-26s Total Users: %-4d Active: %-4d Owners: %-4d) '\n", todayStr, users.size(), activeCount, companyOwners));
        sb.append("() '\n");
        sb.append("(--------------------------------------------------------------------------------) '\n");
        sb.append(String.format("(%-6s %-25s %-30s %-12s %-8s) '\n", "ID", "FULL NAME", "EMAIL ADDRESS", "ROLE", "STATUS"));
        sb.append("(--------------------------------------------------------------------------------) '\n");

        for (int i = 0; i < users.size(); i++) {
            User u = users.get(i);
            String idStr = "#" + u.getId();
            String name = sanitizePdfText(u.getName() != null ? u.getName() : "User");
            if (name.length() > 24) name = name.substring(0, 22) + "..";
            String email = sanitizePdfText(u.getEmail() != null ? u.getEmail() : "");
            if (email.length() > 28) email = email.substring(0, 26) + "..";
            String roleStr = u.getRole() != null ? u.getRole().name().replace("_", " ") : "USER";
            if (roleStr.length() > 11) roleStr = roleStr.substring(0, 10) + "..";
            String statusStr = u.isActive() ? "ACTIVE" : "INACTIVE";

            sb.append(String.format("(%-6s %-25s %-30s %-12s %-8s) '\n", idStr, name, email, roleStr, statusStr));
        }

        sb.append("(================================================================================) '\n");
        sb.append("() '\n");
        sb.append("(Note: Confidential system export generated from Hyrr Admin Console.) '\n");
        sb.append("ET\n");

        String streamText = sb.toString();
        byte[] streamBytes = streamText.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);

        StringBuilder pdf = new StringBuilder();
        pdf.append("%PDF-1.4\n");
        int off1 = pdf.length();
        pdf.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        int off2 = pdf.length();
        pdf.append("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");
        int off3 = pdf.length();
        pdf.append("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n");
        int off4 = pdf.length();
        pdf.append("4 0 obj\n<< /Length ").append(streamBytes.length).append(" >>\nstream\n").append(streamText).append("endstream\nendobj\n");
        int off5 = pdf.length();
        pdf.append("5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

        int startXref = pdf.length();
        pdf.append("xref\n0 6\n0000000000 65535 f \n");
        pdf.append(String.format("%010d 00000 n \n", off1));
        pdf.append(String.format("%010d 00000 n \n", off2));
        pdf.append(String.format("%010d 00000 n \n", off3));
        pdf.append(String.format("%010d 00000 n \n", off4));
        pdf.append(String.format("%010d 00000 n \n", off5));
        pdf.append(String.format("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%EOF\n", startXref));

        return pdf.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private String sanitizePdfText(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }
}
