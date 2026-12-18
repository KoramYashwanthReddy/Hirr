package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityExternalIdentityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class IdentityOAuthService {
    private final IdentityOAuthStateStore stateStore;
    private final IdentitySocialOAuthProviderClient providers;
    private final IdentityExternalIdentityService externalIdentities;
    private final IdentityExternalIdentityRepository externalIdentityRepository;
    private final IdentityEnterpriseSsoPolicyClient ssoPolicy;

    public String createAuthorizationUrl(String provider, String browserBinding) {
        return createAuthorizationUrl(provider, browserBinding, "LOGIN", null);
    }

    public String createAuthorizationUrl(String provider, String browserBinding, String intent, Long userId) {
        if (!providers.enabled(provider)) throw new BadRequestException("OAuth provider is not enabled");
        String verifier = stateStore.verifier();
        var transaction = stateStore.createTransaction(provider, verifier, browserBinding, intent, userId);
        return providers.authorizationUrl(provider, transaction.state(), stateStore.challenge(verifier), transaction.nonce());
    }

    public IdentityUser authenticate(String provider, String code, String state, String browserBinding) {
        var consumed = exchange(provider, code, state, browserBinding);
        if (!"LOGIN".equals(consumed.transaction().intent()))
            throw new BadRequestException("OAuth transaction is for identity linking");
        IdentitySocialOAuthProviderClient.ProviderProfile profile = consumed.profile();
        var existing = externalIdentityRepository.findByProviderAndProviderSubject(profile.provider(), profile.subject()).orElse(null);
        if (ssoPolicy.isRequired(profile.email()) || (existing != null && existing.getUser() != null
                && ssoPolicy.isRequired(existing.getUser().getEmail())))
            throw new BadRequestException("This account must sign in through its required enterprise identity provider");
        return externalIdentities.resolveOrRegisterVerifiedIdentityUser(profile.provider(), profile.issuer(),
                profile.subject(), profile.email(), profile.emailVerified(), profile.firstName(), profile.lastName());
    }

    public void link(Long userId, String provider, String code, String state, String browserBinding) {
        var consumed = exchange(provider, code, state, browserBinding);
        if (userId == null || !"LINK".equals(consumed.transaction().intent()) || !userId.equals(consumed.transaction().userId()))
            throw new BadRequestException("OAuth transaction is not bound to this authenticated account");
        IdentitySocialOAuthProviderClient.ProviderProfile profile = consumed.profile();
        externalIdentities.linkVerifiedIdentity(userId, profile.provider(), profile.issuer(), profile.subject(),
                profile.email(), profile.emailVerified());
    }

    public OAuthCompletion completeFormPost(String provider, String code, String state, String browserBinding) {
        var consumed = exchange(provider, code, state, browserBinding);
        IdentitySocialOAuthProviderClient.ProviderProfile profile = consumed.profile();
        if ("LINK".equals(consumed.transaction().intent())) {
            Long userId = consumed.transaction().userId();
            if (userId == null) throw new BadRequestException("OAuth link is not bound to an authenticated account");
            externalIdentities.linkVerifiedIdentity(userId, profile.provider(), profile.issuer(), profile.subject(),
                    profile.email(), profile.emailVerified());
            return new OAuthCompletion("LINK", null);
        }
        var existing = externalIdentityRepository.findByProviderAndProviderSubject(profile.provider(), profile.subject()).orElse(null);
        if (ssoPolicy.isRequired(profile.email()) || (existing != null && existing.getUser() != null
                && ssoPolicy.isRequired(existing.getUser().getEmail())))
            throw new BadRequestException("This account must sign in through its required enterprise identity provider");
        IdentityUser user = externalIdentities.resolveOrRegisterVerifiedIdentityUser(profile.provider(), profile.issuer(),
                profile.subject(), profile.email(), profile.emailVerified(), profile.firstName(), profile.lastName());
        return new OAuthCompletion("LOGIN", user);
    }

    @Transactional(readOnly = true)
    public List<String> linkedProviders(Long userId) {
        return externalIdentityRepository.findByUserId(userId).stream()
                .map(identity -> identity.getProvider().toUpperCase(java.util.Locale.ROOT)).distinct().sorted().toList();
    }

    private ConsumedProfile exchange(String provider, String code,
            String state, String browserBinding) {
        var transaction = stateStore.consumeTransaction(state, provider, browserBinding);
        var profile = providers.exchange(provider, code, transaction.verifier(), transaction.nonce());
        return new ConsumedProfile(transaction, profile);
    }

    public record OAuthCompletion(String intent, IdentityUser user) {}
    private record ConsumedProfile(IdentityOAuthStateStore.ConsumedTransaction transaction,
                                   IdentitySocialOAuthProviderClient.ProviderProfile profile) {}
}
