package com.hyrrapp.modules.auth.dto;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserResponse {

    private Long id;
    private String name;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;
    private Boolean active;
    private Boolean deleted;
    private LocalDateTime deletedAt;
    private String phone;
    private String bio;
    private String title;
    private String department;
    private String workLocation;
    private String timezone;
    private String employeeId;
    private Boolean twoFactorEnabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static UserResponse fromEntity(User user) {
        if (user == null) {
            return null;
        }
        String displayName = user.getName();
        if (displayName == null || displayName.isBlank()) {
            if (user.getFirstName() != null) {
                displayName = (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
            }
        }
        if (displayName == null || displayName.isBlank()) {
            if (user.getEmail() != null && user.getEmail().contains("@")) {
                displayName = user.getEmail().substring(0, user.getEmail().indexOf("@"));
            } else {
                displayName = "User #" + user.getId();
            }
        }

        return UserResponse.builder()
                .id(user.getId())
                .name(displayName)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.isActive())
                .deleted(user.isDeleted())
                .deletedAt(user.getDeletedAt())
                .phone(user.getPhone())
                .bio(user.getBio())
                .title(user.getTitle())
                .department(user.getDepartment())
                .workLocation(user.getWorkLocation())
                .timezone(user.getTimezone())
                .employeeId(user.getEmployeeId())
                .twoFactorEnabled(user.isTwoFactorEnabled())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
