package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.SearchSessionContextSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for Search Session Context Snapshots (Module 64).
 */
@Repository
public interface SearchSessionContextSnapshotRepository extends JpaRepository<SearchSessionContextSnapshot, Long> {

    List<SearchSessionContextSnapshot> findByTenantIdAndUserIdAndSessionIdOrderByContextVersionDesc(
            Long tenantId, Long userId, String sessionId);

    Optional<SearchSessionContextSnapshot> findByTenantIdAndUserIdAndSessionIdAndContextVersion(
            Long tenantId, Long userId, String sessionId, Integer contextVersion);

    void deleteByTenantIdAndUserIdAndSessionId(Long tenantId, Long userId, String sessionId);
}

