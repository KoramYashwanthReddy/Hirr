package com.hyrrapp.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.hyrrapp.common.validation.StrongPassword;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordRequest {

    @Email(message = "Please provide a valid email address")
    @Size(max = 254, message = "Email must not exceed 254 characters")
    private String email;

    @NotBlank(message = "Reset token is required")
    @Size(max = 128, message = "Reset token is invalid")
    private String token;

    @NotBlank(message = "New password is required")
    @Size(max = 512, message = "Password is too long")
    @StrongPassword
    private String newPassword;
}
