package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.OtpResponse;

public interface OtpService {
    OtpResponse sendOtp(String email);
    OtpResponse verifyOtp(String email, String otpCode);
}
