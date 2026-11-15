package com.hyrrapp.common.sso.repository;

import com.hyrrapp.common.sso.entity.SsoScimCredentialEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SsoScimCredentialRepository extends JpaRepository<SsoScimCredentialEntity, Long> {
    Optional<SsoScimCredentialEntity> findByCredentialId(String credentialId);
    Optional<SsoScimCredentialEntity> findByTokenHashSha256(String tokenHashSha256);
    List<SsoScimCredentialEntity> findAllByConfigId(String configId);
    List<SsoScimCredentialEntity> findAllByCompanyId(Long companyId);
}

