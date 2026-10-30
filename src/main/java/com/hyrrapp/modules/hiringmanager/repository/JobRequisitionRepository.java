package com.hyrrapp.modules.hiringmanager.repository;

import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface JobRequisitionRepository extends JpaRepository<JobRequisition, Long>, JpaSpecificationExecutor<JobRequisition> {

    Optional<JobRequisition> findByRequisitionNumber(String requisitionNumber);

    Optional<JobRequisition> findByIdAndCompanyId(Long id, Long companyId);

    Page<JobRequisition> findByCompanyId(Long companyId, Pageable pageable);

    Page<JobRequisition> findByCompanyIdAndHiringManagerId(Long companyId, Long hiringManagerId, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatusIgnoreCase(Long companyId, String status);

    long countByCompanyIdAndHiringManagerId(Long companyId, Long hiringManagerId);

    long countByCompanyIdAndHiringManagerIdAndStatusIgnoreCase(Long companyId, Long hiringManagerId, String status);

    long countByCompanyIdAndTargetHiringDateBetween(Long companyId, LocalDate start, LocalDate end);

    long countByCompanyIdAndHiringManagerIdAndTargetHiringDateBetween(Long companyId, Long hiringManagerId, LocalDate start, LocalDate end);

    @Query("SELECT r FROM JobRequisition r WHERE " +
           "r.companyId = :companyId AND " +
           "(:hiringManagerId IS NULL OR r.hiringManagerId = :hiringManagerId) AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.requisitionNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(r.department, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(r.location, '')) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR LOWER(r.status) = LOWER(:status)) AND " +
           "(:department IS NULL OR :department = '' OR :department = 'ALL' OR LOWER(COALESCE(r.department, '')) = LOWER(:department)) AND " +
           "(:priority IS NULL OR :priority = '' OR :priority = 'ALL' OR LOWER(COALESCE(r.priority, '')) = LOWER(:priority))")
    Page<JobRequisition> searchRequisitions(
            @Param("companyId") Long companyId,
            @Param("hiringManagerId") Long hiringManagerId,
            @Param("query") String query,
            @Param("status") String status,
            @Param("department") String department,
            @Param("priority") String priority,
            Pageable pageable);

    @Query("SELECT COUNT(r) FROM JobRequisition r WHERE r.companyId = :companyId AND UPPER(r.status) IN ('SUBMITTED', 'UNDER_REVIEW')")
    long countAwaitingApproval(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(r) FROM JobRequisition r WHERE r.companyId = :companyId AND r.hiringManagerId = :hiringManagerId AND UPPER(r.status) IN ('SUBMITTED', 'UNDER_REVIEW')")
    long countAwaitingApprovalForHiringManager(@Param("companyId") Long companyId, @Param("hiringManagerId") Long hiringManagerId);

    @Query("SELECT COUNT(r) FROM JobRequisition r WHERE r.companyId = :companyId AND UPPER(r.status) NOT IN ('CANCELLED', 'REJECTED', 'CLOSED')")
    long countActiveConcurrentRequisitions(@Param("companyId") Long companyId);

    List<JobRequisition> findByCompanyIdAndJobPostingIdNotNull(Long companyId);
}
