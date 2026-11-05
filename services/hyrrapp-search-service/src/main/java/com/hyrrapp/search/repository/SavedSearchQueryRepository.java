package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.SavedSearchQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SavedSearchQueryRepository extends JpaRepository<SavedSearchQuery, Long> {

    Optional<SavedSearchQuery> findByQueryId(String queryId);

    Optional<SavedSearchQuery> findByQueryIdAndTenantId(String queryId, Long tenantId);

    Page<SavedSearchQuery> findByTenantIdAndOwnerUserId(Long tenantId, Long ownerUserId, Pageable pageable);

    Page<SavedSearchQuery> findByTenantIdAndOwnerUserIdAndDomain(Long tenantId, Long ownerUserId, String domain, Pageable pageable);

    @Query("SELECT q FROM SavedSearchQuery q WHERE q.tenantId = :tenantId AND (q.ownerUserId = :userId OR q.visibility = 'SHARED_ORGANIZATION')")
    Page<SavedSearchQuery> findAccessibleQueries(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            Pageable pageable
    );

    @Query("SELECT q FROM SavedSearchQuery q WHERE q.tenantId = :tenantId AND (q.ownerUserId = :userId OR q.visibility = 'SHARED_ORGANIZATION') AND q.domain = :domain")
    Page<SavedSearchQuery> findAccessibleQueriesByDomain(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("domain") String domain,
            Pageable pageable
    );

    long countByTenantIdAndOwnerUserId(Long tenantId, Long ownerUserId);
}

