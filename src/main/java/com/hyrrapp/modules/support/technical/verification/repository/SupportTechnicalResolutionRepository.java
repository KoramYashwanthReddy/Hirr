package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportTechnicalResolutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTechnicalResolutionRepository extends JpaRepository<SupportTechnicalResolutionEntity, Long> {

    Optional<SupportTechnicalResolutionEntity> findByResolutionReference(String resolutionReference);

    List<SupportTechnicalResolutionEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    List<SupportTechnicalResolutionEntity> findByProblemIdOrderByCreatedAtDesc(Long problemId);

    List<SupportTechnicalResolutionEntity> findByHandoffIdOrderByCreatedAtDesc(String handoffId);

    List<SupportTechnicalResolutionEntity> findByCorrectiveActionIdOrderByCreatedAtDesc(Long correctiveActionId);

    List<SupportTechnicalResolutionEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);

    List<SupportTechnicalResolutionEntity> findByStatusOrderByCreatedAtDesc(String status);

    @Query("SELECT r FROM SupportTechnicalResolutionEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:component IS NULL OR LOWER(r.affectedComponent) = LOWER(:component)) AND " +
           "(:search IS NULL OR LOWER(r.title) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(r.resolutionReference) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(r.technicalSummary) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY r.createdAt DESC")
    List<SupportTechnicalResolutionEntity> searchResolutions(
            @Param("companyId") String companyId,
            @Param("status") String status,
            @Param("component") String component,
            @Param("search") String search);

    long countByStatus(String status);

    long countByCompanyId(String companyId);
}

