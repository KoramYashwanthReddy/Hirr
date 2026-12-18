package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.identity.entity.IdentityExternalIdentity;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityExternalIdentityRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import com.hyrrapp.identity.dto.UserResponse;
import com.hyrrapp.identity.entity.Role;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Transactional writer contract for provider identities; callback verification remains a separate boundary. */
@Service
@RequiredArgsConstructor
public class IdentityExternalIdentityService {
    private final IdentityExternalIdentityRepository identityRepository;
    private final IdentityUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final IdentityRegistrationOutboxWriter registrationOutboxWriter;

    /** Persists only provider profiles whose OIDC/provider adapter has verified the email claim. */
    @Transactional
    public UserResponse resolveOrRegisterVerifiedIdentity(String provider, String issuer, String subject,
            String email, boolean emailVerified, String firstName, String lastName) {
        return UserResponse.fromEntity(resolveOrRegisterVerifiedIdentityUser(
                provider, issuer, subject, email, emailVerified, firstName, lastName));
    }

    @Transactional
    public IdentityUser resolveOrRegisterVerifiedIdentityUser(String provider, String issuer, String subject,
            String email, boolean emailVerified, String firstName, String lastName) {
        if (subject == null || subject.isBlank())
            throw new BadRequestException("The provider must supply a stable subject");
        String normalizedProvider = provider == null ? "" : provider.trim().toUpperCase(Locale.ROOT);
        IdentityExternalIdentity linked = identityRepository
                .findByProviderAndProviderSubject(normalizedProvider, subject.trim()).orElse(null);
        if (linked != null) {
            if (issuer != null && linked.getIssuer() != null && !issuer.equals(linked.getIssuer()))
                throw new BadRequestException("Provider issuer does not match the linked identity");
            return linked.getUser();
        }
        if (!emailVerified || email == null || email.isBlank())
            throw new BadRequestException("A verified provider email is required to create an account");
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail))
            throw new BadRequestException("This provider identity is not linked to an existing account");
        if (!registrationOutboxWriter.registrationProvisioningReady())
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Identity registration provisioning is not configured");
        String first = firstName == null || firstName.isBlank()
                ? normalizedEmail.substring(0, normalizedEmail.indexOf('@')) : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        IdentityUser user = userRepository.save(IdentityUser.builder()
                .name((first + " " + last).trim()).firstName(first).lastName(last).email(normalizedEmail)
                .password(passwordEncoder.encode(UUID.randomUUID().toString())).role(Role.USER)
                .active(true).status("ACTIVE").twoFactorEnabled(false).build());
        linkVerifiedIdentity(user.getId(), normalizedProvider, issuer, subject, normalizedEmail, true);
        registrationOutboxWriter.profileInitializationRequested(user.getId(), first, last, normalizedEmail);
        return user;
    }

    @Transactional(readOnly = true)
    public List<IdentityExternalIdentity> listForUser(Long userId) {
        requireUser(userId);
        return identityRepository.findByUserId(userId);
    }

    @Transactional
    public IdentityExternalIdentity linkVerifiedIdentity(Long userId, String provider, String issuer,
                                                           String subject, String verifiedEmail, boolean emailVerified) {
        if (provider == null || provider.isBlank() || subject == null || subject.isBlank())
            throw new BadRequestException("Verified provider identity is required");
        // The adapter has already verified the provider's signed ID token and one-time OIDC nonce.
        // Linking proves control of the provider subject; email is metadata and may be absent/unverified.
        String normalizedProvider = provider.trim().toUpperCase(Locale.ROOT);
        String normalizedIssuer = issuer == null || issuer.isBlank() ? null : issuer.trim();
        if (identityRepository.findByProviderAndProviderSubject(normalizedProvider, subject.trim()).isPresent())
            throw new DuplicateResourceException("Provider identity is already linked");
        IdentityExternalIdentity identity = IdentityExternalIdentity.builder()
                .user(requireUser(userId)).provider(normalizedProvider).issuer(normalizedIssuer)
                .providerSubject(subject.trim())
                .providerEmail(verifiedEmail == null || verifiedEmail.isBlank()
                        ? null : verifiedEmail.trim().toLowerCase(Locale.ROOT))
                .build();
        return identityRepository.save(identity);
    }

    @Transactional
    public void unlink(Long userId, Long identityId) {
        IdentityExternalIdentity identity = identityRepository.findById(identityId)
                .orElseThrow(() -> new ResourceNotFoundException("External identity", "id", identityId));
        if (identity.getUser() == null || !userId.equals(identity.getUser().getId()))
            throw new ResourceNotFoundException("External identity", "id", identityId);
        identityRepository.delete(identity);
    }

    private IdentityUser requireUser(Long userId) {
        if (userId == null) throw new BadRequestException("Authenticated identity is required");
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }
}
