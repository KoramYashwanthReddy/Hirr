package com.hyrrapp.modules.integration.consent.repository;

import com.hyrrapp.modules.integration.consent.entity.IntegrationConsentHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationConsentHistoryRepository extends JpaRepository<IntegrationConsentHistory, Long> {

    List<IntegrationConsentHistory> findByConsentIdOrderByTimestampDesc(Long consentId);

    List<IntegrationConsentHistory> findByInstanceIdOrderByTimestampDesc(Long instanceId);
}
