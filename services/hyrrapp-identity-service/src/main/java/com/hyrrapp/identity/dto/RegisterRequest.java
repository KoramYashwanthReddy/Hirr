package com.hyrrapp.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.hyrrapp.identity.validation.StrongPassword;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(max = 512, message = "Password is too long")
    @StrongPassword
    private String password;

    @NotBlank(message = "A verified email is required")
    @Size(max = 2048, message = "Email verification token is invalid")
    private String emailVerificationToken;

    private String firstName;
    private String lastName;
    private String name;
}
