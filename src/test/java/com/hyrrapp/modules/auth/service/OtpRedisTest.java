package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.redis.RedisProperties;
import com.hyrrapp.modules.auth.dto.OtpResponse;
import com.hyrrapp.modules.auth.service.impl.OtpServiceImpl;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OtpRedisTest {

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private OtpStore otpStore;

    private RedisProperties redisProperties;
    private OtpServiceImpl otpService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        redisProperties = new RedisProperties();

        otpService = new OtpServiceImpl(
                emailCommunicationService,
                otpStore,
                redisProperties
        );
    }

    @Test
    @DisplayName("Should send OTP and store via OtpStore with TTL")
    void testSendOtpRedisSuccess() {
        when(otpStore.isCoolingDown(anyString())).thenReturn(false);
        when(otpStore.storeOtp(anyString(), anyString(), anyLong())).thenReturn(true);

        OtpResponse response = otpService.sendOtp("candidate@example.com");

        assertNotNull(response);
        assertFalse(response.isVerified());
        assertNotNull(response.getGeneratedCode());
        assertEquals("candidate@example.com", response.getEmail());

        verify(otpStore, times(1)).storeOtp(
                eq("candidate@example.com"),
                anyString(),
                eq(300L)
        );
    }

    @Test
    @DisplayName("Should prevent resending OTP before 60 seconds cooldown")
    void testSendOtpCooldownActive() {
        when(otpStore.isCoolingDown("candidate@example.com")).thenReturn(true);

        OtpResponse response = otpService.sendOtp("candidate@example.com");

        assertNotNull(response);
        assertFalse(response.isVerified());
        assertTrue(response.getMessage().contains("wait 60 seconds"));
    }

    @Test
    @DisplayName("Should verify valid OTP from OtpStore and invalidate afterwards")
    void testVerifyOtpSuccess() {
        when(otpStore.getOtp("user@example.com")).thenReturn(Optional.of("123456"));
        when(otpStore.incrementAttempts(anyString(), anyLong())).thenReturn(1L);

        OtpResponse response = otpService.verifyOtp("user@example.com", "123456");

        assertTrue(response.isVerified());
        assertEquals("Email verified successfully!", response.getMessage());

        verify(otpStore, times(1)).removeOtp("user@example.com");
    }

    @Test
    @DisplayName("Should reject invalid OTP code")
    void testVerifyOtpInvalidCode() {
        when(otpStore.getOtp("user@example.com")).thenReturn(Optional.of("123456"));
        when(otpStore.incrementAttempts(anyString(), anyLong())).thenReturn(1L);

        OtpResponse response = otpService.verifyOtp("user@example.com", "999999");

        assertFalse(response.isVerified());
        assertTrue(response.getMessage().contains("Invalid OTP code"));
    }
}
