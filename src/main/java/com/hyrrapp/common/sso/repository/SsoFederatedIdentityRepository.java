package com.hyrrapp.common.sso.repository;

import com.hyrrapp.common.sso.entity.SsoFederatedIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SsoFederatedIdentityRepository extends JpaRepository<SsoFederatedIdentityEntity, Long> {
    Optional<SsoFederatedIdentityEntity> findByFederatedIdentityId(String federatedIdentityId);
    Optional<SsoFederatedIdentityEntity> findByConfigIdAndExternalSubject(String configId, String externalSubject);
    Optional<SsoFederatedIdentityEntity> findByCompanyIdAndUserId(Long companyId, Long userId);
    List<SsoFederatedIdentityEntity> findAllByCompanyId(Long companyId);
    List<SsoFederatedIdentityEntity> findAllByUserId(Long userId);
    List<SsoFederatedIdentityEntity> findAllByEmailIgnoreCase(String email);
    boolean existsByConfigIdAndExternalSubject(String configId, String externalSubject);
}

