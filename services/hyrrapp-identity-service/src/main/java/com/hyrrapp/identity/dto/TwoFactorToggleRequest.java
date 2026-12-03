package com.hyrrapp.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TwoFactorToggleRequest(
        @NotBlank(message = "Current password is required")
        @Size(max = 128, message = "Password is too long")
        String password) {}
