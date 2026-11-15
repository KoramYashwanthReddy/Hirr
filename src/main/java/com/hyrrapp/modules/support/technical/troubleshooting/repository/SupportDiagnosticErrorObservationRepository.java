package com.hyrrapp.modules.support.technical.troubleshooting.repository;

import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportDiagnosticErrorObservationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticErrorObservationRepository extends JpaRepository<SupportDiagnosticErrorObservationEntity, Long> {

    Optional<SupportDiagnosticErrorObservationEntity> findByErrorId(String errorId);

    List<SupportDiagnosticErrorObservationEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    Page<SupportDiagnosticErrorObservationEntity> findByCategory(String category, Pageable pageable);

    Page<SupportDiagnosticErrorObservationEntity> findByStatus(String status, Pageable pageable);

    Page<SupportDiagnosticErrorObservationEntity> findByServiceComponent(String serviceComponent, Pageable pageable);

    @Query("SELECT e FROM SupportDiagnosticErrorObservationEntity e WHERE " +
            "(:category IS NULL OR e.category = :category) AND " +
            "(:status IS NULL OR e.status = :status) AND " +
            "(:serviceComponent IS NULL OR LOWER(e.serviceComponent) = LOWER(:serviceComponent)) AND " +
            "(:caseId IS NULL OR e.caseId = :caseId) AND " +
            "(:httpStatus IS NULL OR e.httpStatus = :httpStatus) AND " +
            "(:query IS NULL OR LOWER(e.errorSummary) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            " LOWER(e.endpointTemplate) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            " LOWER(e.correlationId) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportDiagnosticErrorObservationEntity> searchErrors(
            @Param("category") String category,
            @Param("status") String status,
            @Param("serviceComponent") String serviceComponent,
            @Param("caseId") String caseId,
            @Param("httpStatus") Integer httpStatus,
            @Param("query") String query,
            Pageable pageable
    );

    long countByStatus(String status);

    long countByCategory(String category);

    Optional<SupportDiagnosticErrorObservationEntity> findByCorrelationId(String correlationId);
}

