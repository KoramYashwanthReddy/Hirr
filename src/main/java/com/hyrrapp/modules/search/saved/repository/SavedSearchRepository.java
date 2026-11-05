package com.hyrrapp.modules.search.saved.repository;

import com.hyrrapp.modules.search.saved.entity.SavedSearch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SavedSearchRepository extends JpaRepository<SavedSearch, Long> {

    Optional<SavedSearch> findBySearchId(String searchId);

    Optional<SavedSearch> findBySearchIdAndOwnerUserId(String searchId, Long ownerUserId);

    Page<SavedSearch> findByOwnerUserId(Long ownerUserId, Pageable pageable);

    Page<SavedSearch> findByOwnerUserIdAndDomain(Long ownerUserId, String domain, Pageable pageable);

    Page<SavedSearch> findByOwnerUserIdAndAlertEnabled(Long ownerUserId, Boolean alertEnabled, Pageable pageable);

    Page<SavedSearch> findByOwnerUserIdAndDomainAndAlertEnabled(Long ownerUserId, String domain, Boolean alertEnabled, Pageable pageable);

    List<SavedSearch> findByOwnerUserId(Long ownerUserId);

    long countByOwnerUserId(Long ownerUserId);

    long countByOwnerUserIdAndAlertEnabled(Long ownerUserId, Boolean alertEnabled);

    @Query("SELECT s FROM SavedSearch s WHERE s.alertEnabled = true AND s.status = 'ACTIVE' AND (s.nextExecutionAt IS NULL OR s.nextExecutionAt <= :cutoffTime)")
    List<SavedSearch> findDueAlerts(@Param("cutoffTime") LocalDateTime cutoffTime, Pageable pageable);

    void deleteBySearchIdAndOwnerUserId(String searchId, Long ownerUserId);
}

