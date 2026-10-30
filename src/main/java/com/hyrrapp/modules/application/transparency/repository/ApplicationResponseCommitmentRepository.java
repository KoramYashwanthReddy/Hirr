package com.hyrrapp.modules.application.transparency.repository;

import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationResponseCommitmentRepository extends JpaRepository<ApplicationResponseCommitment, Long> {

    List<ApplicationResponseCommitment> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);

    List<ApplicationResponseCommitment> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);

    Optional<ApplicationResponseCommitment> findFirstByApplicationIdAndStatusInOrderByCreatedAtDesc(
            Long applicationId, Collection<CommitmentStatus> statuses);

    List<ApplicationResponseCommitment> findByCompanyIdAndStatus(Long companyId, CommitmentStatus status);

    @Query("SELECT c FROM ApplicationResponseCommitment c WHERE c.companyId = :companyId ORDER BY c.createdAt DESC")
    List<ApplicationResponseCommitment> findByCompanyIdOrderByCreatedAtDesc(@Param("companyId") Long companyId);

    @Query("SELECT c FROM ApplicationResponseCommitment c WHERE c.status = 'UPCOMING' AND c.expectedResponseDate < :now")
    List<ApplicationResponseCommitment> findAllOverdueUpcoming(@Param("now") LocalDateTime now);

    long countByCompanyIdAndStatus(Long companyId, CommitmentStatus status);
}

