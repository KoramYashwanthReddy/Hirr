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

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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
        when(otpStore.setCooldown(anyString(), anyLong())).thenReturn(true);

        OtpResponse response = otpService.sendOtp("candidate@example.com");

        assertNotNull(response);
        assertFalse(response.isVerified());
        assertTrue(response.isSent());
        assertNull(response.getGeneratedCode());
        assertEquals("candidate@example.com", response.getEmail());

        verify(otpStore, times(1)).storeOtp(
                eq("candidate@example.com"),
                anyString(),
                eq(300L)
        );
        verify(emailCommunicationService).sendEmail(argThat(email ->
                "HYRRAPP Email Verification Code".equals(email.getSubject())));
    }

    @Test
    @DisplayName("Should fail closed when the OTP challenge cannot be stored")
    void testSendOtpStoreFailureDoesNotSendEmail() {
        when(otpStore.isCoolingDown(anyString())).thenReturn(false);
        when(otpStore.setCooldown(anyString(), anyLong())).thenReturn(true);
        when(otpStore.storeOtp(anyString(), anyString(), anyLong())).thenReturn(false);

        OtpResponse response = otpService.sendOtp("candidate@example.com");

        assertFalse(response.isVerified());
        assertTrue(response.getMessage().contains("Unable to start verification"));
        verify(emailCommunicationService, never()).sendEmail(any());
        verify(otpStore).clearCooldown("candidate@example.com");
    }

    @Test
    @DisplayName("Should invalidate the OTP and report delivery failure when email sending throws")
    void testSendOtpDeliveryFailureInvalidatesChallenge() {
        when(otpStore.isCoolingDown(anyString())).thenReturn(false);
        when(otpStore.setCooldown(anyString(), anyLong())).thenReturn(true);
        when(otpStore.storeOtp(anyString(), anyString(), anyLong())).thenReturn(true);
        doThrow(new IllegalStateException("SMTP failure with sensitive details"))
                .when(emailCommunicationService).sendEmail(any());

        OtpResponse response = otpService.sendOtp("candidate@example.com");

        assertFalse(response.isSent());
        assertTrue(response.getMessage().contains("Unable to deliver"));
        verify(otpStore).removeOtp("candidate@example.com");
        verify(otpStore).clearCooldown("candidate@example.com");
    }

    @Test
    @DisplayName("Should reject a resend when atomic cooldown acquisition loses a race")
    void testSendOtpCooldownRaceDoesNotIssueAnotherCode() {
        when(otpStore.isCoolingDown(anyString())).thenReturn(false);
        when(otpStore.setCooldown(anyString(), anyLong())).thenReturn(false);

        OtpResponse response = otpService.sendOtp("candidate@example.com");

        assertFalse(response.isSent());
        assertTrue(response.getMessage().contains("wait 60 seconds"));
        verify(otpStore, never()).storeOtp(anyString(), anyString(), anyLong());
        verify(emailCommunicationService, never()).sendEmail(any());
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
        when(otpStore.verifyAndConsumeOtp("user@example.com", "123456", 300L, 5)).thenReturn(1L);

        OtpResponse response = otpService.verifyOtp("user@example.com", "123456");

        assertTrue(response.isVerified());
        assertEquals("Email verified successfully!", response.getMessage());

        verify(otpStore).verifyAndConsumeOtp("user@example.com", "123456", 300L, 5);
    }

    @Test
    @DisplayName("Should reject invalid OTP code")
    void testVerifyOtpInvalidCode() {
        when(otpStore.verifyAndConsumeOtp("user@example.com", "999999", 300L, 5)).thenReturn(0L);

        OtpResponse response = otpService.verifyOtp("user@example.com", "999999");

        assertFalse(response.isVerified());
        assertTrue(response.getMessage().contains("Invalid OTP code"));
    }

    @Test
    @DisplayName("Should invalidate OTP after the maximum number of failed attempts")
    void testVerifyOtpAttemptLimit() {
        when(otpStore.verifyAndConsumeOtp("user@example.com", "999999", 300L, 5)).thenReturn(-2L);

        OtpResponse response = otpService.verifyOtp("user@example.com", "999999");

        assertFalse(response.isVerified());
        assertTrue(response.getMessage().contains("Too many failed attempts"));
        verify(otpStore).verifyAndConsumeOtp("user@example.com", "999999", 300L, 5);
    }

    @Test
    @DisplayName("Development OTP store permits only one concurrent successful consumption")
    void testOtpCanOnlyBeConsumedOnceConcurrently() throws Exception {
        DevelopmentOtpStore localStore = new DevelopmentOtpStore();
        localStore.storeOtp("user@example.com", "123456", 300);
        CountDownLatch start = new CountDownLatch(1);
        CompletableFuture<Long> first = CompletableFuture.supplyAsync(() -> consumeAfter(start, localStore));
        CompletableFuture<Long> second = CompletableFuture.supplyAsync(() -> consumeAfter(start, localStore));
        start.countDown();

        assertEquals(java.util.List.of(-1L, 1L), java.util.stream.Stream.of(
                first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)).sorted().toList());
    }

    @Test
    @DisplayName("Development OTP store invalidates the code after five failed attempts")
    void testOtpAttemptLimitIsEnforced() {
        DevelopmentOtpStore localStore = new DevelopmentOtpStore();
        localStore.storeOtp("user@example.com", "123456", 300);

        for (int attempt = 0; attempt < 5; attempt++) {
            assertEquals(0L, localStore.verifyAndConsumeOtp("user@example.com", "999999", 300, 5));
        }
        assertEquals(-2L, localStore.verifyAndConsumeOtp("user@example.com", "123456", 300, 5));
        assertEquals(-1L, localStore.verifyAndConsumeOtp("user@example.com", "123456", 300, 5));
    }

    @Test
    @DisplayName("Development OTP store atomically grants only one concurrent send cooldown")
    void testCooldownCanOnlyBeAcquiredOnceConcurrently() throws Exception {
        DevelopmentOtpStore localStore = new DevelopmentOtpStore();
        CountDownLatch start = new CountDownLatch(1);
        CompletableFuture<Boolean> first = CompletableFuture.supplyAsync(() -> acquireAfter(start, localStore));
        CompletableFuture<Boolean> second = CompletableFuture.supplyAsync(() -> acquireAfter(start, localStore));
        start.countDown();

        assertEquals(java.util.List.of(false, true), java.util.stream.Stream.of(
                first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)).sorted().toList());
    }

    private long consumeAfter(CountDownLatch start, DevelopmentOtpStore store) {
        try {
            if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("OTP consume test timed out");
            return store.verifyAndConsumeOtp("user@example.com", "123456", 300, 5);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("OTP consume test interrupted", interrupted);
        }
    }

    private boolean acquireAfter(CountDownLatch start, DevelopmentOtpStore store) {
        try {
            if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("OTP cooldown test timed out");
            return store.setCooldown("user@example.com", 60);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("OTP cooldown test interrupted", interrupted);
        }
    }
}
