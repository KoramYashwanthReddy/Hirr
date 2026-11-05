package com.hyrrapp.search.analytics;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SearchAnalyticsEventRepository extends JpaRepository<SearchAnalyticsEvent, Long> {

    List<SearchAnalyticsEvent> findByTenantId(Long tenantId);

    List<SearchAnalyticsEvent> findByTenantIdAndCreatedAtAfter(Long tenantId, LocalDateTime after);

    long countByTenantId(Long tenantId);

    long countByTenantIdAndIsZeroResultTrue(Long tenantId);

    long countByTenantIdAndIsRefinementTrue(Long tenantId);

    long countByTenantIdAndEventType(Long tenantId, SearchAnalyticsEventType eventType);

    @Modifying
    @Query("DELETE FROM SearchAnalyticsEvent e WHERE e.tenantId = :tenantId")
    void deleteByTenantId(@Param("tenantId") Long tenantId);

    @Modifying
    @Query("DELETE FROM SearchAnalyticsEvent e WHERE e.createdAt < :cutoff")
    void deleteByCreatedAtBefore(@Param("cutoff") LocalDateTime cutoff);
}

