package com.hyrrapp.search.analytics;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SearchFeedbackRepository extends JpaRepository<SearchFeedback, Long> {

    List<SearchFeedback> findByTenantId(Long tenantId);

    List<SearchFeedback> findByTenantIdAndCreatedAtAfter(Long tenantId, LocalDateTime after);

    long countByTenantId(Long tenantId);

    long countByTenantIdAndCategory(Long tenantId, SearchFeedbackCategory category);

    @Modifying
    @Query("DELETE FROM SearchFeedback f WHERE f.tenantId = :tenantId")
    void deleteByTenantId(@Param("tenantId") Long tenantId);

    @Modifying
    @Query("DELETE FROM SearchFeedback f WHERE f.createdAt < :cutoff")
    void deleteByCreatedAtBefore(@Param("cutoff") LocalDateTime cutoff);
}

