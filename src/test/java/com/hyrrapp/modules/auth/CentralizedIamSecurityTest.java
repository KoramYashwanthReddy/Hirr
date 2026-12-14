package com.hyrrapp.modules.auth;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.modules.auth.dto.*;
import com.hyrrapp.modules.auth.entity.RefreshToken;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class CentralizedIamSecurityTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User testUser;
    private final String rawPassword = "SecurePassword123!";

    @AfterEach
    void cleanRefreshTokens() {
        refreshTokenRepository.deleteAll();
    }

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        testUser = userRepository.findByEmail("iam.security.test@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("IAM Test User")
                        .firstName("IAM")
                        .lastName("Tester")
                        .email("iam.security.test@hyrrapp.com")
                        .password(passwordEncoder.encode(rawPassword))
                        .role(Role.USER)
                        .active(true)
                        .build()));
        testUser.setActive(true);
        testUser.setPassword(passwordEncoder.encode(rawPassword));
        testUser = userRepository.saveAndFlush(testUser);
    }

    @Test
    @DisplayName("Module 10.2: Successful authentication issues signed JWT and cryptographically random refresh token")
    void testIssueRefreshTokenOnSuccessfulLogin() {
        LoginRequest loginRequest = new LoginRequest("iam.security.test@hyrrapp.com", rawPassword);
        AuthResponse response = authService.login(loginRequest);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getRefreshToken()).isNotBlank();
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getUser()).isNotNull();
        assertThat(response.getUser().getEmail()).isEqualTo("iam.security.test@hyrrapp.com");

        // Verify JWT validation
        assertThat(jwtTokenProvider.validateToken(response.getAccessToken())).isTrue();
        assertThat(jwtTokenProvider.getUsernameFromToken(response.getAccessToken())).isEqualTo("iam.security.test@hyrrapp.com");

        // Verify refresh token storage in DB
        String tokenHash = refreshTokenService.hashToken(response.getRefreshToken());
        RefreshToken tokenEntity = refreshTokenRepository.findByTokenHash(tokenHash).orElse(null);

        assertThat(tokenEntity).isNotNull();
        assertThat(tokenEntity.getUser().getId()).isEqualTo(testUser.getId());
        assertThat(tokenEntity.isRevoked()).isFalse();
        assertThat(tokenEntity.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    @DisplayName("Module 10.4: Refresh token rotation issues new access and refresh tokens and revokes predecessor")
    @Transactional
    void testRefreshTokenRotationSuccess() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("192.168.1.100");
        request.addHeader("User-Agent", "Mozilla/5.0 TestBrowser");

        // 1. Initial creation
        RefreshTokenResult initialResult = refreshTokenService.createRefreshToken(testUser, request);
        String initialRawToken = initialResult.getRawToken();
        String initialHash = initialResult.getTokenHash();

        // 2. Perform rotation
        AuthResponse rotatedResponse = refreshTokenService.rotateRefreshToken(initialRawToken, request);

        assertThat(rotatedResponse).isNotNull();
        assertThat(rotatedResponse.getAccessToken()).isNotBlank();
        assertThat(rotatedResponse.getRefreshToken()).isNotBlank();
        assertThat(rotatedResponse.getRefreshToken()).isNotEqualTo(initialRawToken);

        // 3. Verify predecessor token is now revoked with successor lineage
        RefreshToken predecessor = refreshTokenRepository.findByTokenHash(initialHash).orElseThrow();
        assertThat(predecessor.isRevoked()).isTrue();
        assertThat(predecessor.getRevokedReason()).isEqualTo("ROTATED");
        assertThat(predecessor.getReplacedByHash()).isNotBlank();

        // 4. Verify successor token is active in DB
        String successorHash = refreshTokenService.hashToken(rotatedResponse.getRefreshToken());
        assertThat(predecessor.getReplacedByHash()).isEqualTo(successorHash);

        RefreshToken successor = refreshTokenRepository.findByTokenHash(successorHash).orElseThrow();
        assertThat(successor.isRevoked()).isFalse();
        assertThat(successor.getUser().getId()).isEqualTo(testUser.getId());
    }

    @Test
    @DisplayName("Module 10.4: Replay attack detection revokes entire token family for compromised identity")
    @Transactional
    void testReplayAttackDetectionAndRevocation() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");

        // 1. Issue token A
        RefreshTokenResult tokenA = refreshTokenService.createRefreshToken(testUser, request);

        // 2. Rotate token A -> produces token B
        AuthResponse tokenBResponse = refreshTokenService.rotateRefreshToken(tokenA.getRawToken(), request);
        String tokenBHash = refreshTokenService.hashToken(tokenBResponse.getRefreshToken());

        // 3. Attacker replays compromised token A!
        assertThatThrownBy(() -> refreshTokenService.rotateRefreshToken(tokenA.getRawToken(), request))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Invalid or revoked refresh token");

        // 4. Verify containment: ALL tokens for this user must now be revoked
        RefreshToken recordA = refreshTokenRepository.findByTokenHash(tokenA.getTokenHash()).orElseThrow();
        RefreshToken recordB = refreshTokenRepository.findByTokenHash(tokenBHash).orElseThrow();

        assertThat(recordA.isRevoked()).isTrue();
        assertThat(recordB.isRevoked()).isTrue();
        assertThat(recordB.getRevokedReason()).isEqualTo("SUSPECTED_TOKEN_REPLAY_ATTACK");
    }

    @Test
    @DisplayName("Module 10.4: Concurrent refresh of one credential is serialized and detected as replay")
    void testConcurrentRefreshReplayIsSerialized() throws Exception {
        long initialCredentialVersion = testUser.getCredentialVersion();
        var issued = refreshTokenService.createRefreshToken(testUser, new MockHttpServletRequest());
        CountDownLatch start = new CountDownLatch(1);

        CompletableFuture<Boolean> first = CompletableFuture.supplyAsync(() -> rotateAfter(start, issued.getRawToken()));
        CompletableFuture<Boolean> second = CompletableFuture.supplyAsync(() -> rotateAfter(start, issued.getRawToken()));
        start.countDown();

        boolean firstSucceeded = first.get(10, TimeUnit.SECONDS);
        boolean secondSucceeded = second.get(10, TimeUnit.SECONDS);

        assertThat(List.of(firstSucceeded, secondSucceeded)).containsExactlyInAnyOrder(true, false);
        assertThat(refreshTokenRepository.findAllByUserAndRevokedFalse(testUser)).isEmpty();
        assertThat(userRepository.findById(testUser.getId()).orElseThrow().getCredentialVersion())
                .isEqualTo(initialCredentialVersion + 1);
    }

    private boolean rotateSuccessfully(String rawToken) {
        try {
            refreshTokenService.rotateRefreshToken(rawToken, new MockHttpServletRequest());
            return true;
        } catch (UnauthorizedException expectedReplay) {
            return false;
        }
    }

    private boolean rotateAfter(CountDownLatch start, String rawToken) {
        try {
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent refresh test did not start in time");
            }
            return rotateSuccessfully(rawToken);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrent refresh test was interrupted", interrupted);
        }
    }

    @Test
    @DisplayName("Module 10.4: Expired refresh token is rejected and marked revoked")
    @Transactional
    void testExpiredRefreshTokenRejection() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        // Create expired token record directly
        String rawToken = "expired-raw-token-sample";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        RefreshToken expiredEntity = RefreshToken.builder()
                .user(testUser)
                .tokenHash(tokenHash)
                .sessionId(java.util.UUID.randomUUID().toString())
                .expiresAt(Instant.now().minusSeconds(3600)) // 1 hour ago
                .revoked(false)
                .build();
        refreshTokenRepository.save(expiredEntity);

        assertThatThrownBy(() -> refreshTokenService.rotateRefreshToken(rawToken, request))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Refresh token has expired");

        RefreshToken updated = refreshTokenRepository.findByTokenHash(tokenHash).orElseThrow();
        assertThat(updated.isRevoked()).isTrue();
        assertThat(updated.getRevokedReason()).isEqualTo("EXPIRED");
    }

    @Test
    @DisplayName("Module 10.4: Non-existent refresh token throws UnauthorizedException")
    void testNonExistentRefreshTokenRejection() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertThatThrownBy(() -> refreshTokenService.rotateRefreshToken("completely-bogus-token", request))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Invalid refresh token");
    }

    @Test
    @DisplayName("Module 10.4: User logout revokes all active refresh tokens for that user")
    @Transactional
    void testUserLogoutRevokesTokens() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        refreshTokenService.createRefreshToken(testUser, request);
        refreshTokenService.createRefreshToken(testUser, request);

        List<RefreshToken> activeBefore = refreshTokenRepository.findAllByUserAndRevokedFalse(testUser);
        assertThat(activeBefore).hasSize(2);

        refreshTokenService.revokeAllUserTokens(testUser.getId(), "USER_LOGOUT");

        List<RefreshToken> activeAfter = refreshTokenRepository.findAllByUserAndRevokedFalse(testUser);
        assertThat(activeAfter).isEmpty();
    }

    @Test
    @DisplayName("Module 10.3: SHA-256 token hashing produces 64-character deterministic lowercase hex")
    void testSha256TokenHashing() {
        String token = "sample-secret-value-12345";
        String hash1 = refreshTokenService.hashToken(token);
        String hash2 = refreshTokenService.hashToken(token);

        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).hasSize(64);
        assertThat(hash1).matches("^[a-f0-9]{64}$");
        assertThat(hash1).isNotEqualTo(token);
    }

    @Test
    @DisplayName("Module 10.6: Enterprise role model preservation")
    void testRoleBasedAuthorizationModelIntegrity() {
        Set<String> detectedRoles = Arrays.stream(Role.values())
                .map(Enum::name)
                .collect(Collectors.toSet());

        assertThat(detectedRoles).contains(
                "ADMIN",
                "SUPER_ADMIN",
                "MODERATOR",
                "COMPANY_OWNER",
                "COMPANY_ADMIN",
                "RECRUITER",
                "HIRING_MANAGER",
                "INTERVIEWER",
                "USER"
        );
    }

    @Test
    @DisplayName("Module 10.7: Tenant context - Company membership grants role only when ACTIVE")
    void testTenantIsolationViaCompanyMembership() {
        Company testCompany = Company.builder()
                .name("Tenant Corp")
                .domain("tenantcorp.com")
                .build();

        CompanyMember activeMember = CompanyMember.builder()
                .company(testCompany)
                .user(testUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        UserPrincipal principalActive = UserPrincipal.create(testUser, List.of(activeMember));
        Set<String> authoritiesActive = principalActive.getAuthorities().stream()
                .map(Object::toString)
                .collect(Collectors.toSet());

        assertThat(authoritiesActive).contains("ROLE_USER", "ROLE_RECRUITER");

        // When membership is suspended or inactive
        CompanyMember suspendedMember = CompanyMember.builder()
                .company(testCompany)
                .user(testUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.SUSPENDED)
                .build();

        UserPrincipal principalSuspended = UserPrincipal.create(testUser, List.of(suspendedMember));
        Set<String> authoritiesSuspended = principalSuspended.getAuthorities().stream()
                .map(Object::toString)
                .collect(Collectors.toSet());

        assertThat(authoritiesSuspended).contains("ROLE_USER");
        assertThat(authoritiesSuspended).doesNotContain("ROLE_RECRUITER");
    }

    @Test
    @DisplayName("Module 10.5: Generic authentication failure on invalid password")
    void testGenericAuthenticationFailureMasksAccountExistence() {
        LoginRequest badRequest = new LoginRequest("iam.security.test@hyrrapp.com", "WrongPassword999!");
        assertThatThrownBy(() -> authService.login(badRequest))
                .isInstanceOf(BadCredentialsException.class);
    }
}
