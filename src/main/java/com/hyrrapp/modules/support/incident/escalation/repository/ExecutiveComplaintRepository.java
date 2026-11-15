package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.ExecutiveComplaintEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExecutiveComplaintRepository extends JpaRepository<ExecutiveComplaintEntity, Long> {

    Optional<ExecutiveComplaintEntity> findByComplaintReference(String complaintReference);

    List<ExecutiveComplaintEntity> findByEscalationId(Long escalationId);

    List<ExecutiveComplaintEntity> findByCaseId(String caseId);

    List<ExecutiveComplaintEntity> findByCompanyId(Long companyId);

    long countByStatus(String status);

    long countByStatusIn(List<String> statuses);

    @Query("SELECT c FROM ExecutiveComplaintEntity c WHERE " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:category IS NULL OR c.category = :category) AND " +
           "(:confidentiality IS NULL OR c.confidentialityLevel = :confidentiality) AND " +
           "(:query IS NULL OR LOWER(c.complaintReference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.subject) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.companyName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.customerContactName) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<ExecutiveComplaintEntity> searchComplaints(
            @Param("status") String status,
            @Param("category") String category,
            @Param("confidentiality") String confidentiality,
            @Param("query") String query,
            Pageable pageable
    );
}

