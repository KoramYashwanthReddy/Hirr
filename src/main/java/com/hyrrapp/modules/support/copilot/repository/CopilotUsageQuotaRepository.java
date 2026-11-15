package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotUsageQuotaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface CopilotUsageQuotaRepository extends JpaRepository<CopilotUsageQuotaEntity, Long> {
    List<CopilotUsageQuotaEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
    List<CopilotUsageQuotaEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    long countByUserIdAndCreatedAtAfter(String userId, Instant since);
    long countByCompanyIdAndCreatedAtAfter(String companyId, Instant since);
    long countByUserIdAndTicketReferenceAndOperationTypeAndCreatedAtAfter(
            String userId, String ticketReference, String operationType, Instant since);
}

