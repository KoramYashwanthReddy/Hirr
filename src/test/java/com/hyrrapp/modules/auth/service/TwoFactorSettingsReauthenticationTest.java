package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.impl.TwoFactorServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TwoFactorSettingsReauthenticationTest {

    @Mock private OtpService otpService;
    @Mock private UserRepository userRepository;
    @Mock private JwtTokenProvider tokenProvider;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private TwoFactorChallengeStore challengeStore;
    @Mock private RefreshTokenService refreshTokenService;

    private TwoFactorServiceImpl twoFactorService;
    private User user;

    @BeforeEach
    void setUp() {
        twoFactorService = new TwoFactorServiceImpl(
                otpService, userRepository, tokenProvider, passwordEncoder, challengeStore, refreshTokenService);
        user = User.builder()
                .id(41L)
                .name("Test User")
                .email("user@example.test")
                .password("hashed-password")
                .role(Role.USER)
                .active(true)
                .twoFactorEnabled(false)
                .build();
        lenient().when(userRepository.findByEmail("user@example.test")).thenReturn(Optional.of(user));
        lenient().when(userRepository.findById(41L)).thenReturn(Optional.of(user));
        lenient().when(userRepository.findByIdForUpdate(41L)).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Enabling 2FA requires the current password")
    void enableRejectsIncorrectPassword() {
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> twoFactorService.enable("user@example.test", "wrong-password"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Current password is incorrect");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Starting 2FA enrollment sends a code but does not enable the factor")
    void enableStartsEnrollmentAfterPasswordVerification() {
        when(passwordEncoder.matches("current-password", "hashed-password")).thenReturn(true);
        when(otpService.sendOtp("user@example.test", OtpPurpose.TWO_FACTOR_ENROLLMENT))
                .thenReturn(com.hyrrapp.modules.auth.dto.OtpResponse.builder().sent(true).build());

        var result = twoFactorService.enable("user@example.test", "current-password");

        assertThat(result.isTwoFactorEnabled()).isFalse();
        verify(otpService).sendOtp("user@example.test", OtpPurpose.TWO_FACTOR_ENROLLMENT);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("2FA is enabled only after the enrollment code is verified")
    void enableAfterCodeVerification() {
        when(otpService.verifyOtp("user@example.test", "123456", OtpPurpose.TWO_FACTOR_ENROLLMENT))
                .thenReturn(com.hyrrapp.modules.auth.dto.OtpResponse.builder()
                        .verified(true).message("verified").build());
        when(userRepository.save(user)).thenReturn(user);

        var result = twoFactorService.confirmEnable("user@example.test", "123456");

        assertThat(result.isTwoFactorEnabled()).isTrue();
        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAllUserTokens(41L, "TWO_FACTOR_ENABLED");
        verify(userRepository).incrementCredentialVersion(41L);
    }

    @Test
    @DisplayName("An invalid enrollment code does not enable 2FA or revoke sessions")
    void invalidEnrollmentCodeDoesNotChangeSecurityState() {
        when(otpService.verifyOtp("user@example.test", "000000", OtpPurpose.TWO_FACTOR_ENROLLMENT))
                .thenReturn(com.hyrrapp.modules.auth.dto.OtpResponse.builder()
                        .verified(false).message("Invalid verification code").build());

        assertThatThrownBy(() -> twoFactorService.confirmEnable("user@example.test", "000000"))
                .isInstanceOf(BadRequestException.class);

        assertThat(user.isTwoFactorEnabled()).isFalse();
        verify(userRepository, never()).save(any(User.class));
        verify(refreshTokenService, never()).revokeAllUserTokens(anyLong(), anyString());
        verify(userRepository, never()).incrementCredentialVersion(anyLong());
    }

    @Test
    @DisplayName("Disabling 2FA also requires the current password")
    void disableRejectsIncorrectPassword() {
        user.setTwoFactorEnabled(true);
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> twoFactorService.beginDisable("user@example.test", "wrong-password"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Current password is incorrect");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Starting 2FA disable sends a code but leaves the factor enabled")
    void disableRequiresCodeAfterPasswordVerification() {
        user.setTwoFactorEnabled(true);
        when(passwordEncoder.matches("current-password", "hashed-password")).thenReturn(true);
        when(otpService.sendOtp("user@example.test", OtpPurpose.TWO_FACTOR_DISABLE))
                .thenReturn(com.hyrrapp.modules.auth.dto.OtpResponse.builder().sent(true).build());

        var result = twoFactorService.beginDisable("user@example.test", "current-password");

        assertThat(result.isTwoFactorEnabled()).isTrue();
        verify(otpService).sendOtp("user@example.test", OtpPurpose.TWO_FACTOR_DISABLE);
        verify(userRepository, never()).save(any(User.class));
        verify(refreshTokenService, never()).revokeAllUserTokens(anyLong(), anyString());
    }

    @Test
    @DisplayName("Disabling 2FA requires a valid code and revokes existing sessions")
    void disableRevokesExistingSessionsAfterCodeVerification() {
        user.setTwoFactorEnabled(true);
        when(otpService.verifyOtp("user@example.test", "123456", OtpPurpose.TWO_FACTOR_DISABLE))
                .thenReturn(com.hyrrapp.modules.auth.dto.OtpResponse.builder().verified(true).build());
        when(userRepository.save(user)).thenReturn(user);

        var result = twoFactorService.confirmDisable("user@example.test", "123456");

        assertThat(result.isTwoFactorEnabled()).isFalse();
        verify(otpService).verifyOtp("user@example.test", "123456", OtpPurpose.TWO_FACTOR_DISABLE);
        verify(refreshTokenService).revokeAllUserTokens(41L, "TWO_FACTOR_DISABLED");
        verify(userRepository).incrementCredentialVersion(41L);
    }

    @Test
    @DisplayName("2FA challenge rejects malformed temporary credentials before storage access")
    void malformedChallengeIsRejected() {
        assertThatThrownBy(() -> twoFactorService.resend("../../invalid"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Session expired or invalid");
        verifyNoInteractions(challengeStore, userRepository);
    }

    @Test
    @DisplayName("2FA challenge is not issued when credentials changed after primary authentication")
    void initiateRejectsStaleCredentialVersion() {
        user.setCredentialVersion(2L);

        assertThatThrownBy(() -> twoFactorService.initiate("user@example.test", 1L))
                .isInstanceOf(org.springframework.security.authentication.CredentialsExpiredException.class);
        verifyNoInteractions(challengeStore, otpService);
    }

    @Test
    @DisplayName("Resend invalidates a challenge when the account no longer has 2FA enabled")
    void resendRejectsDisabledFactor() {
        when(challengeStore.find("valid-token"))
                .thenReturn(Optional.of(new TwoFactorChallengeStore.Challenge(41L, user.getCredentialVersion())));

        assertThatThrownBy(() -> twoFactorService.resend("valid-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("challenge is no longer valid");
        verify(challengeStore).remove("valid-token");
        verifyNoInteractions(otpService);
    }

    @Test
    @DisplayName("Pending 2FA challenge is rejected after the account credential version changes")
    void verifyRejectsChallengeIssuedBeforeCredentialChange() {
        user.setTwoFactorEnabled(true);
        user.setCredentialVersion(2L);
        when(challengeStore.find("valid-token"))
                .thenReturn(Optional.of(new TwoFactorChallengeStore.Challenge(41L, 1L)));

        assertThatThrownBy(() -> twoFactorService.verifyAndIssueToken("valid-token", "123456", null))
                .isInstanceOf(org.springframework.security.authentication.DisabledException.class);
        verify(userRepository).findByIdForUpdate(41L);
        verify(userRepository, never()).findById(41L);
        verify(challengeStore).remove("valid-token");
        verifyNoInteractions(otpService, refreshTokenService);
    }

    @Test
    @DisplayName("Resend rejects pending 2FA challenge after the account credential version changes")
    void resendRejectsChallengeIssuedBeforeCredentialChange() {
        user.setTwoFactorEnabled(true);
        user.setCredentialVersion(2L);
        when(challengeStore.find("valid-token"))
                .thenReturn(Optional.of(new TwoFactorChallengeStore.Challenge(41L, 1L)));

        assertThatThrownBy(() -> twoFactorService.resend("valid-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("challenge is no longer valid");
        verify(challengeStore).remove("valid-token");
        verifyNoInteractions(otpService);
    }
}
