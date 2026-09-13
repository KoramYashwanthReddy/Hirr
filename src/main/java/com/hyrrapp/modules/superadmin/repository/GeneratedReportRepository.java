package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.GeneratedReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GeneratedReportRepository extends JpaRepository<GeneratedReport, Long> {

    List<GeneratedReport> findAllByOrderByGeneratedAtDesc();

    Page<GeneratedReport> findAllByOrderByGeneratedAtDesc(Pageable pageable);

    @Query("SELECT r FROM GeneratedReport r WHERE " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.type) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.category) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.generatedBy) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.format) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:category IS NULL OR :category = '' OR UPPER(r.category) = UPPER(:category)) AND " +
           "(:format IS NULL OR :format = '' OR UPPER(r.format) LIKE UPPER(CONCAT('%', :format, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR UPPER(r.status) = UPPER(:status)) " +
           "ORDER BY r.generatedAt DESC")
    Page<GeneratedReport> findWithFilters(
            @Param("query") String query,
            @Param("category") String category,
            @Param("format") String format,
            @Param("status") String status,
            Pageable pageable
    );
}
