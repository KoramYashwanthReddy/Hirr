package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotDraftEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CopilotDraftRepository extends JpaRepository<CopilotDraftEntity, Long> {
    Optional<CopilotDraftEntity> findByDraftId(String draftId);
    Optional<CopilotDraftEntity> findFirstByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotDraftEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotDraftEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

