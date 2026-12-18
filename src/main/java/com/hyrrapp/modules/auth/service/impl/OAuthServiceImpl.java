package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.sso.service.EnterpriseSsoService;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.dto.OAuthUserInfo;
import com.hyrrapp.modules.auth.dto.RefreshTokenResult;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.ExternalIdentity;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.ExternalIdentityRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.OAuthProviderClient;
import com.hyrrapp.modules.auth.service.OAuthService;
import com.hyrrapp.modules.auth.service.OAuthStateService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OAuthServiceImpl implements OAuthService {
    @org.springframework.beans.factory.annotation.Autowired private com.hyrrapp.mfa.MfaPolicy mfaPolicy;


    private final OAuthStateService oAuthStateService;
    private final UserRepository userRepository;
    private final ExternalIdentityRepository externalIdentityRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final Map<OAuthProvider, OAuthProviderClient> providerClients;
    private final TwoFactorService twoFactorService;
    private final RefreshTokenService refreshTokenService;

    @Autowired(required = false)
    private DeviceTrustService deviceTrustService;

    @Autowired(required = false)
    private EnterpriseSsoService enterpriseSsoService;

    @Autowired
    public OAuthServiceImpl(
            OAuthStateService oAuthStateService,
            UserRepository userRepository,
            ExternalIdentityRepository externalIdentityRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            List<OAuthProviderClient> clientList,
            TwoFactorService twoFactorService,
            RefreshTokenService refreshTokenService) {
        this.oAuthStateService = oAuthStateService;
        this.userRepository = userRepository;
        this.externalIdentityRepository = externalIdentityRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.providerClients = clientList.stream().collect(Collectors.toMap(OAuthProviderClient::getProvider, Function.identity()));
        this.twoFactorService = twoFactorService;
        this.refreshTokenService = refreshTokenService;
    }

    /** Compatibility constructor for callers that do not use the Spring container. */
    public OAuthServiceImpl(
            OAuthStateService oAuthStateService,
            UserRepository userRepository,
            ExternalIdentityRepository externalIdentityRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            List<OAuthProviderClient> clientList) {
        this(oAuthStateService, userRepository, externalIdentityRepository, passwordEncoder,
                tokenProvider, clientList, null, null);
    }

    public OAuthServiceImpl(
            OAuthStateService oAuthStateService,
            UserRepository userRepository,
            ExternalIdentityRepository externalIdentityRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            List<OAuthProviderClient> clientList,
            TwoFactorService twoFactorService) {
        this(oAuthStateService, userRepository, externalIdentityRepository, passwordEncoder,
                tokenProvider, clientList, twoFactorService, null);
    }

    @Override
    public OAuthInitResponse getAuthUrl(OAuthProvider provider) {
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    public OAuthInitResponse getAuthUrl(OAuthProvider provider, String browserBinding) {
        OAuthProviderClient client = providerClients.get(provider);
        if (client == null) {
            throw new BusinessException("OAuth provider '" + provider + "' is not supported");
        }
        if (!client.isEnabled()) {
            throw new BusinessException("OAuth provider '" + provider + "' is not enabled");
        }

        String verifier = oAuthStateService.generateCodeVerifier();
        String challenge = oAuthStateService.generateCodeChallenge(verifier);
        String state = browserBinding == null
                ? oAuthStateService.generateState(provider, verifier)
                : oAuthStateService.generateState(provider, verifier, browserBinding);

        String authUrl = client.buildAuthorizationUrl(state, challenge);

        return OAuthInitResponse.builder()
                .provider(provider)
                .authUrl(authUrl)
                .state(state)
                .build();
    }

    @Override
    @Transactional
    public AuthResponse processCallback(OAuthProvider provider, String code, String state) {
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    @Transactional
    public AuthResponse processCallback(OAuthProvider provider, String code, String state, HttpServletRequest request) {
        throw new BusinessException("OAuth browser binding is required");
    }

    @Override
    @Transactional
    public AuthResponse processCallback(OAuthProvider provider, String code, String state,
                                        HttpServletRequest request, String browserBinding) {
        OAuthUserInfo userInfo = verifyProviderCallback(provider, code, state, browserBinding);
        User user = findOrCreateUser(userInfo);
        if (enterpriseSsoService != null && enterpriseSsoService.isSsoRequiredForEmail(user.getEmail())) {
            log.warn("OAuth sign-in blocked by required enterprise SSO policy for user id={} provider={}",
                    user.getId(), provider);
            throw new BusinessException("SSO_REQUIRED: Enterprise Single Sign-On is required for this account. "
                    + "Please authenticate via your company identity provider.");
        }
        if (!user.isActive() || user.isDeleted()) {
            throw new DisabledException("User account is inactive or disabled.");
        }

        boolean forceChallenge = mfaPolicy != null && mfaPolicy.challenge(user.getId(), user.getRole(),
                user.isTwoFactorEnabled(), user.getFailedAuthCount());
        boolean trustedDevice = user.isTwoFactorEnabled() && !forceChallenge
                && deviceTrustService != null
                && deviceTrustService.isTrustedDevice(user.getId(), request);
        if (user.isTwoFactorEnabled() && !trustedDevice) {
            if (twoFactorService == null) {
                throw new IllegalStateException("Two-factor authentication is not configured.");
            }
            String tempToken = twoFactorService.initiate(user.getEmail(), user.getCredentialVersion());
            return AuthResponse.twoFactorRequired(tempToken, maskEmail(user.getEmail()),
                    twoFactorService.challengeMethod(user.getId()));
        }

        UserPrincipal userPrincipal = UserPrincipal.create(user);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                userPrincipal, null, userPrincipal.getAuthorities());

        String refreshToken = null;
        String sessionId = null;
        if (refreshTokenService != null) {
            RefreshTokenResult refreshResult = refreshTokenService.createRefreshToken(user, request);
            refreshToken = refreshResult.getRawToken();
            sessionId = refreshResult.getSessionId();
        }
        String jwt = sessionId != null
                ? tokenProvider.generateTokenFromUserDetails(userPrincipal, sessionId)
                : tokenProvider.generateToken(authentication);
        log.info("Successfully authenticated user id={} via {} OAuth", user.getId(), provider);

        return AuthResponse.of(jwt, refreshToken, tokenProvider.getExpirationMs(), UserResponse.fromEntity(user));
    }

    @Override
    @Transactional
    public void linkProvider(Long userId, OAuthProvider provider, String code, String state, String browserBinding) {
        if (userId == null) {
            throw new BusinessException("Authenticated user is required to link an OAuth provider");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isActive() || user.isDeleted()) {
            throw new DisabledException("User account is inactive or disabled.");
        }

        OAuthUserInfo userInfo = verifyProviderCallback(provider, code, state, browserBinding);
        String verifiedEmail = normalizeVerifiedEmail(userInfo);
        if (!verifiedEmail.equalsIgnoreCase(user.getEmail())) {
            throw new BusinessException("OAuth account email must match your HirrApp account email to link.");
        }

        var existingIdentity = externalIdentityRepository.findByProviderAndProviderSubject(provider, userInfo.getSubject());
        if (existingIdentity.isPresent()) {
            if (!existingIdentity.get().getUser().getId().equals(user.getId())) {
                throw new BusinessException("This provider identity is already linked to another HirrApp account.");
            }
            return;
        }

        ExternalIdentity identity = ExternalIdentity.builder()
                .user(user)
                .provider(provider)
                .providerSubject(userInfo.getSubject())
                .providerEmail(verifiedEmail)
                .build();
        externalIdentityRepository.save(identity);
        log.info("Linked {} OAuth identity to user id={}", provider, user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OAuthProvider> getLinkedProviders(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return externalIdentityRepository.findByUserId(userId).stream()
                .map(ExternalIdentity::getProvider)
                .distinct()
                .toList();
    }

    private OAuthUserInfo verifyProviderCallback(OAuthProvider provider, String code, String state, String browserBinding) {
        OAuthProviderClient client = providerClients.get(provider);
        if (client == null) {
            throw new BusinessException("OAuth provider '" + provider + "' is not supported");
        }
        if (!client.isEnabled()) {
            throw new BusinessException("OAuth provider '" + provider + "' is not enabled");
        }

        String codeVerifier = browserBinding == null
                ? oAuthStateService.validateAndConsumeState(state, provider)
                : oAuthStateService.validateAndConsumeState(state, provider, browserBinding);
        OAuthUserInfo userInfo = client.fetchUserInfo(code, codeVerifier);

        if (userInfo == null || userInfo.getProvider() != provider) {
            throw new BusinessException("OAuth provider identity could not be validated");
        }
        if (userInfo.getSubject() == null || userInfo.getSubject().isBlank()
                || userInfo.getSubject().length() > 150) {
            throw new BusinessException("Failed to retrieve valid subject identifier from " + provider);
        }
        return userInfo;
    }

    private String normalizeVerifiedEmail(OAuthUserInfo userInfo) {
        String email = userInfo.getEmail() != null ? userInfo.getEmail().trim().toLowerCase(java.util.Locale.ROOT) : "";
        if (!userInfo.isEmailVerified() || email.isBlank() || email.length() > 100
                || !email.contains("@") || email.chars().anyMatch(Character::isWhitespace)) {
            throw new BusinessException("This provider has not supplied a verified email address. Verify your email before linking or creating an account.");
        }
        return email;
    }

    private String maskEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) return "your registered email";
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        return (local.length() <= 1 ? local : local.substring(0, 1) + "***") + email.substring(at);
    }

    private User findOrCreateUser(OAuthUserInfo userInfo) {
        // 1. Check if external identity is already linked
        var existingIdentity = externalIdentityRepository.findByProviderAndProviderSubject(userInfo.getProvider(), userInfo.getSubject());
        if (existingIdentity.isPresent()) {
            return existingIdentity.get().getUser();
        }

        // 2. A matching email address is not proof that this provider subject belongs
        // to the existing HirrApp account. Only a provider subject already linked to
        // that account may authenticate it; email-based linking must never happen here.
        String email = userInfo.getEmail() != null ? userInfo.getEmail().trim().toLowerCase(java.util.Locale.ROOT) : "";
        if (!userInfo.isEmailVerified() || email.isBlank() || email.length() > 100
                || !email.contains("@") || email.chars().anyMatch(Character::isWhitespace)) {
            throw new BusinessException("This provider has not supplied a verified email address. Verify your email before creating an account.");
        }
        User user;

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("This provider identity is not linked to a HirrApp account. Sign in using an existing linked method or contact support.");
        } else {
            String fName = userInfo.getFirstName() != null && !userInfo.getFirstName().isBlank()
                    ? userInfo.getFirstName()
                    : (email.contains("@") ? email.substring(0, email.indexOf('@')) : "OAuth");

            String lName = userInfo.getLastName() != null ? userInfo.getLastName() : "User";

            user = User.builder()
                    .name((fName + " " + lName).trim())
                    .firstName(fName)
                    .lastName(lName)
                    .email(email)
                    .password(passwordEncoder.encode(UUID.randomUUID().toString())) // Secure random unguessable password
                    .role(Role.USER)
                    .active(true)
                    .build();

            user = userRepository.save(user);
            log.info("Created new HyrrApp user id={} via {} registration", user.getId(), userInfo.getProvider());
        }

        // 3. Link new ExternalIdentity to user
        ExternalIdentity identity = ExternalIdentity.builder()
                .user(user)
                .provider(userInfo.getProvider())
                .providerSubject(userInfo.getSubject())
                .providerEmail(email)
                .build();

        externalIdentityRepository.save(identity);
        return user;
    }
}
