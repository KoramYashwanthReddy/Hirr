package com.hyrrapp.modules.integration.oauth.repository;

import com.hyrrapp.modules.integration.oauth.entity.IntegrationExternalAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IntegrationExternalAccountRepository extends JpaRepository<IntegrationExternalAccount, Long> {

    Optional<IntegrationExternalAccount> findByInstanceId(Long instanceId);

    Optional<IntegrationExternalAccount> findByProviderIdAndExternalAccountId(String providerId, String externalAccountId);

    boolean existsByInstanceId(Long instanceId);

    void deleteByInstanceId(Long instanceId);
}
