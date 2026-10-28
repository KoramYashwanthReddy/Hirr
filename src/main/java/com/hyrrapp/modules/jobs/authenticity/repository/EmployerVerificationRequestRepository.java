package com.hyrrapp.modules.jobs.authenticity.repository;

import com.hyrrapp.modules.jobs.authenticity.entity.EmployerVerificationRequest;
import com.hyrrapp.modules.jobs.authenticity.enums.EmployerVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployerVerificationRequestRepository extends JpaRepository<EmployerVerificationRequest, Long> {

    List<EmployerVerificationRequest> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<EmployerVerificationRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<EmployerVerificationRequest> findTopByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<EmployerVerificationRequest> findTopByUserIdOrderByCreatedAtDesc(Long userId);

    Page<EmployerVerificationRequest> findByStatus(EmployerVerificationStatus status, Pageable pageable);

    @Query("SELECT r FROM EmployerVerificationRequest r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.companyName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.officialEmail) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.businessRegistrationNumber) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<EmployerVerificationRequest> findFiltered(
            @Param("status") EmployerVerificationStatus status,
            @Param("query") String query,
            Pageable pageable
    );

    long countByStatus(EmployerVerificationStatus status);
}
