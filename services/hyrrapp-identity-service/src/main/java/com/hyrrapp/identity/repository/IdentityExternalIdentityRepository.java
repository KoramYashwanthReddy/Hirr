package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityExternalIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IdentityExternalIdentityRepository extends JpaRepository<IdentityExternalIdentity, Long> {

    Optional<IdentityExternalIdentity> findByProviderAndProviderSubject(String provider, String providerSubject);

    List<IdentityExternalIdentity> findByUserId(Long userId);
}
