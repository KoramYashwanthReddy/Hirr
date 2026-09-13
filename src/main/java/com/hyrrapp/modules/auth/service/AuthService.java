package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.dto.RegisterRequest;
import com.hyrrapp.modules.auth.dto.UserResponse;

import com.hyrrapp.modules.auth.dto.ForgotPasswordRequest;
import com.hyrrapp.modules.auth.dto.ForgotPasswordResponse;
import com.hyrrapp.modules.auth.dto.ResetPasswordRequest;

public interface AuthService {

    UserResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserResponse getCurrentUser(String email);

    ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request);

    void resetPassword(ResetPasswordRequest request);
}
