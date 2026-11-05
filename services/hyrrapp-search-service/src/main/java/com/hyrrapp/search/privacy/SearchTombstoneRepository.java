package com.hyrrapp.search.privacy;

import com.hyrrapp.search.document.SearchEntityType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link SearchTombstone}.
 */
@Repository
public interface SearchTombstoneRepository extends JpaRepository<SearchTombstone, Long> {

    Optional<SearchTombstone> findByEntityTypeAndEntityId(SearchEntityType entityType, Long entityId);

    boolean existsByEntityTypeAndEntityId(SearchEntityType entityType, Long entityId);

    List<SearchTombstone> findByTenantId(Long tenantId);

    @Modifying
    @Query("DELETE FROM SearchTombstone t WHERE t.expiresAt < :cutoff")
    int deleteExpiredTombstones(@Param("cutoff") LocalDateTime cutoff);
}

