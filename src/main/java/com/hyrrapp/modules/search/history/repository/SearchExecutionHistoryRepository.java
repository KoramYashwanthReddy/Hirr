package com.hyrrapp.modules.search.history.repository;

import com.hyrrapp.modules.search.history.entity.SearchExecutionHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface SearchExecutionHistoryRepository extends JpaRepository<SearchExecutionHistory, Long> {

    Optional<SearchExecutionHistory> findByExecutionId(String executionId);

    Optional<SearchExecutionHistory> findByExecutionIdAndUserId(String executionId, Long userId);

    Page<SearchExecutionHistory> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT h FROM SearchExecutionHistory h WHERE h.userId = :userId " +
           "AND (:domain IS NULL OR h.domain = :domain) " +
           "AND (:status IS NULL OR h.status = :status) " +
           "AND (:searchQuery IS NULL OR LOWER(h.queryText) LIKE LOWER(CONCAT('%', :searchQuery, '%')) OR LOWER(h.title) LIKE LOWER(CONCAT('%', :searchQuery, '%')) OR LOWER(h.filtersSummary) LIKE LOWER(CONCAT('%', :searchQuery, '%'))) " +
           "AND (:fromTime IS NULL OR h.executedAt >= :fromTime) " +
           "AND (:toTime IS NULL OR h.executedAt <= :toTime)")
    Page<SearchExecutionHistory> searchHistory(
            @Param("userId") Long userId,
            @Param("domain") String domain,
            @Param("status") String status,
            @Param("searchQuery") String searchQuery,
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime,
            Pageable pageable
    );

    long countByUserId(Long userId);

    @Modifying
    @Query("DELETE FROM SearchExecutionHistory h WHERE h.executionId = :executionId AND h.userId = :userId")
    void deleteByExecutionIdAndUserId(@Param("executionId") String executionId, @Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM SearchExecutionHistory h WHERE h.userId = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM SearchExecutionHistory h WHERE h.executedAt < :cutoffTime")
    int deleteOlderThan(@Param("cutoffTime") LocalDateTime cutoffTime);
}

