package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAdminRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    @Size(max = 100, message = "Email must not exceed 100 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 6, max = 100, message = "Password must be between 6 and 100 characters")
    private String password;

    /** Optional phone number — not persisted to user entity, used for welcome email context. */
    @Size(max = 20, message = "Phone number must not exceed 20 characters")
    private String phone;

    /** Selected administrator role (e.g. ADMIN, SUPER_ADMIN, MODERATOR). Defaults to ADMIN. */
    private String role;

    /** Account active status. Defaults to true. */
    private Boolean active;
}
