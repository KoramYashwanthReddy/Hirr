package com.hyrrapp.modules.search.export.repository;

import com.hyrrapp.modules.search.export.entity.SearchExportJob;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SearchExportJobRepository extends JpaRepository<SearchExportJob, Long> {

    Optional<SearchExportJob> findByJobId(String jobId);

    Optional<SearchExportJob> findByJobIdAndUserId(String jobId, Long userId);

    Page<SearchExportJob> findByUserId(Long userId, Pageable pageable);

    Page<SearchExportJob> findByUserIdAndStatus(Long userId, ExportJobStatus status, Pageable pageable);

    @Query("SELECT j FROM SearchExportJob j WHERE j.status = :status AND j.expiresAt < :now")
    List<SearchExportJob> findExpiredJobs(@Param("status") ExportJobStatus status, @Param("now") LocalDateTime now);

    @Query("SELECT j FROM SearchExportJob j WHERE j.userId = :userId AND " +
           "(:status IS NULL OR j.status = :status) ORDER BY j.createdAt DESC")
    Page<SearchExportJob> findUserJobsFiltered(
            @Param("userId") Long userId,
            @Param("status") ExportJobStatus status,
            Pageable pageable
    );
}

