package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotMissingInfoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CopilotMissingInfoRepository extends JpaRepository<CopilotMissingInfoEntity, Long> {
    Optional<CopilotMissingInfoEntity> findByFindingId(String findingId);
    List<CopilotMissingInfoEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotMissingInfoEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

