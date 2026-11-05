package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.PopularSearchQuery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PopularSearchQueryRepository extends JpaRepository<PopularSearchQuery, Long> {

    Optional<PopularSearchQuery> findByNormalizedQueryAndCategoryAndTenantId(
            String normalizedQuery, String category, Long tenantId);

    Optional<PopularSearchQuery> findByNormalizedQueryAndCategoryAndTenantIdIsNull(
            String normalizedQuery, String category);

    void deleteByTenantId(Long tenantId);

    @Query("SELECT p FROM PopularSearchQuery p WHERE p.tenantId IS NULL AND p.uniqueUsersCount >= :minUsers AND (:category IS NULL OR p.category = :category OR p.category = 'ALL') ORDER BY p.searchCount DESC, p.query ASC")
    List<PopularSearchQuery> findGlobalPopularQueries(
            @Param("minUsers") Long minUsers,
            @Param("category") String category,
            Pageable pageable);

    @Query("SELECT p FROM PopularSearchQuery p WHERE p.tenantId = :tenantId AND p.uniqueUsersCount >= :minUsers AND (:category IS NULL OR p.category = :category OR p.category = 'ALL') ORDER BY p.searchCount DESC, p.query ASC")
    List<PopularSearchQuery> findTenantPopularQueries(
            @Param("tenantId") Long tenantId,
            @Param("minUsers") Long minUsers,
            @Param("category") String category,
            Pageable pageable);

    @Query("SELECT p FROM PopularSearchQuery p WHERE (p.tenantId = :tenantId OR (p.tenantId IS NULL AND :includeGlobal = true)) AND p.uniqueUsersCount >= :minUsers AND LOWER(p.query) LIKE LOWER(CONCAT(:prefix, '%')) ORDER BY p.searchCount DESC, p.query ASC")
    List<PopularSearchQuery> findPopularSuggestions(
            @Param("prefix") String prefix,
            @Param("tenantId") Long tenantId,
            @Param("includeGlobal") boolean includeGlobal,
            @Param("minUsers") Long minUsers,
            Pageable pageable);
}

