package com.hyrrapp.modules.integration.repository;

import com.hyrrapp.modules.integration.entity.IntegrationWizardSession;
import com.hyrrapp.modules.integration.model.WizardSessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationWizardSessionRepository extends JpaRepository<IntegrationWizardSession, Long> {

    Optional<IntegrationWizardSession> findBySessionId(String sessionId);

    List<IntegrationWizardSession> findByUserIdAndStatus(Long userId, WizardSessionStatus status);

    List<IntegrationWizardSession> findByStatusAndExpiresAtBefore(WizardSessionStatus status, LocalDateTime now);
}
