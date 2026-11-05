package com.hyrrapp.modules.search.export.repository;

import com.hyrrapp.modules.search.export.entity.SearchReport;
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
public interface SearchReportRepository extends JpaRepository<SearchReport, Long> {

    Optional<SearchReport> findByReportId(String reportId);

    Optional<SearchReport> findByReportIdAndUserId(String reportId, Long userId);

    @Query("SELECT r FROM SearchReport r WHERE r.userId = :userId AND r.deletedAt IS NULL ORDER BY r.createdAt DESC")
    Page<SearchReport> findActiveByUserId(@Param("userId") Long userId, Pageable pageable);

    List<SearchReport> findByUserIdAndDeletedAtIsNull(Long userId);

    long countByUserIdAndDeletedAtIsNull(Long userId);

    @Query("SELECT r FROM SearchReport r WHERE r.userId = :userId AND r.deletedAt IS NULL AND " +
           "(:query IS NULL OR LOWER(r.reportName) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY r.createdAt DESC")
    Page<SearchReport> searchActiveUserReports(
            @Param("userId") Long userId,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("SELECT r FROM SearchReport r WHERE r.deletedAt IS NULL AND r.expiresAt < :now")
    List<SearchReport> findExpiredReports(@Param("now") LocalDateTime now);
}

