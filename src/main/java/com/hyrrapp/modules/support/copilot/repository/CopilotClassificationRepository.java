package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotClassificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CopilotClassificationRepository extends JpaRepository<CopilotClassificationEntity, Long> {
    Optional<CopilotClassificationEntity> findByClassificationId(String classificationId);
    Optional<CopilotClassificationEntity> findFirstByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotClassificationEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotClassificationEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

