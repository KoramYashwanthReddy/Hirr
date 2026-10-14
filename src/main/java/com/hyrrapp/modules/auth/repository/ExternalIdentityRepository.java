package com.hyrrapp.modules.auth.repository;

import com.hyrrapp.modules.auth.entity.ExternalIdentity;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentity, Long> {
    Optional<ExternalIdentity> findByProviderAndProviderSubject(OAuthProvider provider, String providerSubject);
    Optional<ExternalIdentity> findByProviderAndIssuerAndProviderSubject(OAuthProvider provider, String issuer, String providerSubject);
    List<ExternalIdentity> findByUserId(Long userId);
    boolean existsByProviderAndProviderSubject(OAuthProvider provider, String providerSubject);
}
