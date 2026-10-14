package com.hyrrapp.modules.integration.vault.repository;

import com.hyrrapp.modules.integration.vault.entity.IntegrationCredential;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IntegrationCredentialRepository extends JpaRepository<IntegrationCredential, Long> {

    Optional<IntegrationCredential> findByInstanceId(Long instanceId);

    boolean existsByInstanceId(Long instanceId);

    void deleteByInstanceId(Long instanceId);
}
