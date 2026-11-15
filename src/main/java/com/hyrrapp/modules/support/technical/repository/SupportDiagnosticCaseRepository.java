package com.hyrrapp.modules.support.technical.repository;

import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticCaseRepository extends JpaRepository<SupportDiagnosticCaseEntity, Long> {

    Optional<SupportDiagnosticCaseEntity> findByCaseId(String caseId);

    Optional<SupportDiagnosticCaseEntity> findByCaseReference(String caseReference);

    List<SupportDiagnosticCaseEntity> findByTicketReference(String ticketReference);

    List<SupportDiagnosticCaseEntity> findByAssignedEngineerId(String engineerId);

    List<SupportDiagnosticCaseEntity> findByOwningTeamId(String teamId);

    List<SupportDiagnosticCaseEntity> findByStatus(String status);

    long countByStatus(String status);

    long countByAssignedEngineerIdAndStatusNotIn(String engineerId, Collection<String> terminalStatuses);

    long countByAssignedEngineerIdIsNullAndStatusNotIn(Collection<String> terminalStatuses);

    long countBySeverityAndStatusNotIn(String severity, Collection<String> terminalStatuses);

    long countByPriorityAndStatusNotIn(String priority, Collection<String> terminalStatuses);

    @Query("SELECT c FROM SupportDiagnosticCaseEntity c WHERE " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:severity IS NULL OR c.severity = :severity) AND " +
           "(:priority IS NULL OR c.priority = :priority) AND " +
           "(:category IS NULL OR c.category = :category) AND " +
           "(:assignedEngineerId IS NULL OR c.assignedEngineerId = :assignedEngineerId) AND " +
           "(:owningTeamId IS NULL OR c.owningTeamId = :owningTeamId) AND " +
           "(:search IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(c.caseReference) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(c.ticketReference) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<SupportDiagnosticCaseEntity> searchCases(
            @Param("status") String status,
            @Param("severity") String severity,
            @Param("priority") String priority,
            @Param("category") String category,
            @Param("assignedEngineerId") String assignedEngineerId,
            @Param("owningTeamId") String owningTeamId,
            @Param("search") String search,
            Pageable pageable
    );
}

