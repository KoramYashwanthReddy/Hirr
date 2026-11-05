package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.RecentSearchHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecentSearchHistoryRepository extends JpaRepository<RecentSearchHistory, Long> {

    List<RecentSearchHistory> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);

    List<RecentSearchHistory> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<RecentSearchHistory> findByUserIdAndQueryIgnoreCase(Long userId, String query);

    Optional<RecentSearchHistory> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("DELETE FROM RecentSearchHistory r WHERE r.id = :id AND r.userId = :userId")
    void deleteByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    void deleteByUserId(Long userId);

    long countByUserId(Long userId);

    List<RecentSearchHistory> findByUserIdAndQueryContainingIgnoreCaseOrderByCreatedAtDesc(
            Long userId, String query, Pageable pageable);

    List<RecentSearchHistory> findByUserIdOrderByCreatedAtAsc(Long userId, Pageable pageable);

    @Modifying
    @Query("DELETE FROM RecentSearchHistory r WHERE r.createdAt < :cutoff")
    void deleteByCreatedAtBefore(@Param("cutoff") LocalDateTime cutoff);
}
