package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.RecruiterTask;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruiterTaskRepository extends JpaRepository<RecruiterTask, Long> {

    List<RecruiterTask> findByCompanyIdAndStatusIn(Long companyId, Collection<HiringActionStatus> statuses);

    List<RecruiterTask> findByCompanyIdAndRecruiterIdAndStatusIn(Long companyId, Long recruiterId, Collection<HiringActionStatus> statuses);

    Page<RecruiterTask> findByCompanyIdAndRecruiterId(Long companyId, Long recruiterId, Pageable pageable);

    Optional<RecruiterTask> findByIdAndCompanyId(Long id, Long companyId);

    long countByCompanyIdAndStatus(Long companyId, HiringActionStatus status);

    long countByCompanyIdAndRecruiterIdAndStatus(Long companyId, Long recruiterId, HiringActionStatus status);

    @Query("SELECT COUNT(t) FROM RecruiterTask t WHERE t.company.id = :companyId AND t.status = :status AND t.completedAt >= :since")
    long countCompletedSince(@Param("companyId") Long companyId, @Param("status") HiringActionStatus status, @Param("since") LocalDateTime since);
}
