package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CalendarAuditLogRepository extends JpaRepository<CalendarAuditLog, Long>, JpaSpecificationExecutor<CalendarAuditLog> {

    List<CalendarAuditLog> findTop50ByOrderByTimestampDesc();

    List<CalendarAuditLog> findTop50ByCompanyIdOrderByTimestampDesc(Long companyId);

    @Query("SELECT l FROM CalendarAuditLog l WHERE (:companyId IS NULL OR l.companyId = :companyId) " +
           "AND l.timestamp >= :since ORDER BY l.timestamp DESC")
    List<CalendarAuditLog> findRecentLogs(
            @Param("companyId") Long companyId,
            @Param("since") LocalDateTime since
    );

    long countByTimestampGreaterThanEqual(LocalDateTime timestamp);

    long countByCompanyIdAndTimestampGreaterThanEqual(Long companyId, LocalDateTime timestamp);

    long countByOutcomeAndTimestampGreaterThanEqual(String outcome, LocalDateTime timestamp);

    long countByCompanyIdAndOutcomeAndTimestampGreaterThanEqual(Long companyId, String outcome, LocalDateTime timestamp);
}
