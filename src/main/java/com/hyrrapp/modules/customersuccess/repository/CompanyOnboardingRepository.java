package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.CompanyOnboardingEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("customerSuccessCompanyOnboardingRepository")
public interface CompanyOnboardingRepository extends JpaRepository<CompanyOnboardingEntity, Long> {

    Optional<CompanyOnboardingEntity> findByOnboardingId(String onboardingId);

    List<CompanyOnboardingEntity> findByCompanyId(Long companyId);

    Optional<CompanyOnboardingEntity> findFirstByCompanyIdAndStatusIn(Long companyId, List<String> statuses);

    boolean existsByCompanyIdAndStatusIn(Long companyId, List<String> statuses);

    @Query("SELECT o FROM CompanyOnboardingEntity o WHERE " +
           "(:query IS NULL OR :query = '' OR LOWER(o.onboardingId) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(o.assignedOwnerName, '')) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR o.status = :status) AND " +
           "(:companyId IS NULL OR o.companyId = :companyId) AND " +
           "(:ownerId IS NULL OR o.assignedOwnerId = :ownerId)")
    Page<CompanyOnboardingEntity> searchOnboardings(
            @Param("query") String query,
            @Param("status") String status,
            @Param("companyId") Long companyId,
            @Param("ownerId") Long ownerId,
            Pageable pageable);

    long countByStatus(String status);

    long countByAssignedOwnerIdIsNull();

    List<CompanyOnboardingEntity> findByStatusIn(List<String> statuses);
}

