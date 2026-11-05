package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.SearchSessionContext;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Spring Data JPA Repository for Search Session Contexts (Module 64).
 */
@Repository
public interface SearchSessionContextRepository extends JpaRepository<SearchSessionContext, Long> {

    Optional<SearchSessionContext> findByTenantIdAndUserIdAndSessionId(Long tenantId, Long userId, String sessionId);

    Optional<SearchSessionContext> findFirstByTenantIdAndUserIdOrderByUpdatedAtDesc(Long tenantId, Long userId);

    void deleteByTenantIdAndUserIdAndSessionId(Long tenantId, Long userId, String sessionId);

    @Modifying
    @Query("DELETE FROM SearchSessionContext s WHERE s.expiresAt < :cutoff")
    int deleteExpiredContexts(@Param("cutoff") LocalDateTime cutoff);
}

