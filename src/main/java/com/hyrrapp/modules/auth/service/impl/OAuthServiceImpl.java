package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.dto.OAuthUserInfo;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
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

    private final OAuthStateService oAuthStateService;
    private final UserRepository userRepository;
    private final ExternalIdentityRepository externalIdentityRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final Map<OAuthProvider, OAuthProviderClient> providerClients;

    public OAuthServiceImpl(
            OAuthStateService oAuthStateService,
            UserRepository userRepository,
            ExternalIdentityRepository externalIdentityRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            List<OAuthProviderClient> clientList) {
        this.oAuthStateService = oAuthStateService;
        this.userRepository = userRepository;
        this.externalIdentityRepository = externalIdentityRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.providerClients = clientList.stream().collect(Collectors.toMap(OAuthProviderClient::getProvider, Function.identity()));
    }

    @Override
    public OAuthInitResponse getAuthUrl(OAuthProvider provider) {
        OAuthProviderClient client = providerClients.get(provider);
        if (client == null) {
            throw new BusinessException("OAuth provider '" + provider + "' is not supported");
        }

        String verifier = oAuthStateService.generateCodeVerifier();
        String challenge = oAuthStateService.generateCodeChallenge(verifier);
        String state = oAuthStateService.generateState(provider, verifier);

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
        OAuthProviderClient client = providerClients.get(provider);
        if (client == null) {
            throw new BusinessException("OAuth provider '" + provider + "' is not supported");
        }

        String codeVerifier = oAuthStateService.validateAndConsumeState(state, provider);
        OAuthUserInfo userInfo = client.fetchUserInfo(code, codeVerifier);

        if (userInfo.getSubject() == null || userInfo.getSubject().isBlank()) {
            throw new BusinessException("Failed to retrieve valid subject identifier from " + provider);
        }

        User user = findOrCreateUser(userInfo);

        UserPrincipal userPrincipal = UserPrincipal.create(user);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                userPrincipal, null, userPrincipal.getAuthorities());

        String jwt = tokenProvider.generateToken(authentication);
        log.info("Successfully authenticated user [{}] via {} OAuth", user.getEmail(), provider);

        return AuthResponse.builder()
                .accessToken(jwt)
                .tokenType("Bearer")
                .user(UserResponse.fromEntity(user))
                .build();
    }

    private User findOrCreateUser(OAuthUserInfo userInfo) {
        // 1. Check if external identity is already linked
        var existingIdentity = externalIdentityRepository.findByProviderAndProviderSubject(userInfo.getProvider(), userInfo.getSubject());
        if (existingIdentity.isPresent()) {
            return existingIdentity.get().getUser();
        }

        // 2. Never use an email match as proof of account ownership. Existing accounts
        // must explicitly link the provider while authenticated; JIT creation is the
        // only automatic path for this legacy fixed-provider flow.
        String email = userInfo.getEmail() != null ? userInfo.getEmail().trim().toLowerCase() : "";
        User user;

        if (!email.isBlank() && userRepository.existsByEmail(email)) {
            if (userInfo.isEmailVerified()) {
                user = userRepository.findByEmail(email).orElseThrow();
                log.info("Linking verified {} identity to existing user [{}]", userInfo.getProvider(), user.getEmail());
            } else {
                throw new BusinessException("This provider identity is not linked. Sign in with your HirrApp account and link it from Identity Settings.");
            }
        } else {
            String fName = userInfo.getFirstName() != null && !userInfo.getFirstName().isBlank()
                    ? userInfo.getFirstName()
                    : (email.contains("@") ? email.substring(0, email.indexOf('@')) : "OAuth");

            String lName = userInfo.getLastName() != null ? userInfo.getLastName() : "User";

            user = User.builder()
                    .name((fName + " " + lName).trim())
                    .firstName(fName)
                    .lastName(lName)
                    .email(email.isBlank() ? "user-" + UUID.randomUUID() + "@hyrr.app" : email)
                    .password(passwordEncoder.encode(UUID.randomUUID().toString())) // Secure random unguessable password
                    .role(Role.USER)
                    .active(true)
                    .build();

            user = userRepository.save(user);
            log.info("Created new HyrrApp user [{}] via {} registration", user.getEmail(), userInfo.getProvider());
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
