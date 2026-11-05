package com.hyrrapp.modules.search.export.repository;

import com.hyrrapp.modules.search.export.entity.SearchExportAuditRecord;
import com.hyrrapp.modules.search.export.enums.ExportAuditAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SearchExportAuditRecordRepository extends JpaRepository<SearchExportAuditRecord, Long> {

    Optional<SearchExportAuditRecord> findByAuditId(String auditId);

    Page<SearchExportAuditRecord> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    @Query("SELECT a FROM SearchExportAuditRecord a WHERE a.userId = :userId AND " +
           "(:actionType IS NULL OR a.actionType = :actionType) ORDER BY a.createdAt DESC")
    Page<SearchExportAuditRecord> findUserAuditRecords(
            @Param("userId") Long userId,
            @Param("actionType") ExportAuditAction actionType,
            Pageable pageable
    );
}

