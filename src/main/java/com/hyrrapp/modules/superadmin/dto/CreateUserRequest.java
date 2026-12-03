package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.auth.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.hyrrapp.common.validation.StrongPassword;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    @Size(max = 100, message = "Email must not exceed 100 characters")
    private String email;

    @StrongPassword(optional = true)
    private String password;

    @Size(max = 30, message = "Phone number must not exceed 30 characters")
    private String phone;

    private Role role;

    private String status;

    private String location;

    private String company;

    @Size(max = 100, message = "Department must not exceed 100 characters")
    private String department;

    private String manager;

    private Boolean active;

    private Boolean twoFactorEnabled;

    private LocalDate accountExpiryDate;

    private Boolean sendWelcomeEmail;

    private Boolean requirePasswordChange;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;
}
