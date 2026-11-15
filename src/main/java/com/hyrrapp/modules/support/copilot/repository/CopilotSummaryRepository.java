package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotSummaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CopilotSummaryRepository extends JpaRepository<CopilotSummaryEntity, Long> {
    Optional<CopilotSummaryEntity> findBySummaryId(String summaryId);
    Optional<CopilotSummaryEntity> findFirstByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotSummaryEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotSummaryEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

