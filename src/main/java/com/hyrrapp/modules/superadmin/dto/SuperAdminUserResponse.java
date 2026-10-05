package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminUserResponse {

    private Long id;
    private String userCode;
    private String name;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private Role role;
    private String status;
    private boolean active;
    private boolean deleted;
    private String location;
    private String company;
    private String department;
    private String manager;
    private Boolean twoFactorEnabled;
    private LocalDate accountExpiryDate;
    private String notes;
    private LocalDateTime deletedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static SuperAdminUserResponse fromEntity(User user) {
        if (user == null) {
            return null;
        }
        String statusStr = user.getStatus();
        if (statusStr == null || statusStr.isBlank()) {
            statusStr = user.isActive() ? "ACTIVE" : "SUSPENDED";
        }
        String formattedId = String.format("USR%03d", user.getId());

        return SuperAdminUserResponse.builder()
                .id(user.getId())
                .userCode(formattedId)
                .name(user.getName())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .status(statusStr)
                .active(user.isActive())
                .deleted(user.isDeleted())
                .location(user.getWorkLocation())
                .company(user.getCompanyName())
                .department(user.getDepartment())
                .manager(user.getAssignedManager())
                .twoFactorEnabled(user.getTwoFactorEnabled())
                .accountExpiryDate(user.getAccountExpiryDate())
                .notes(user.getNotes())
                .deletedAt(user.getDeletedAt())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
