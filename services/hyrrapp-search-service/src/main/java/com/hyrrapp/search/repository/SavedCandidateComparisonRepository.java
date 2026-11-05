package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.SavedCandidateComparison;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedCandidateComparisonRepository extends JpaRepository<SavedCandidateComparison, Long>, JpaSpecificationExecutor<SavedCandidateComparison> {

    List<SavedCandidateComparison> findByTenantIdOrderByUpdatedAtDesc(Long tenantId);

    List<SavedCandidateComparison> findByTenantIdAndOwnerUserIdOrderByUpdatedAtDesc(Long tenantId, Long ownerUserId);

    Optional<SavedCandidateComparison> findByComparisonIdAndTenantId(String comparisonId, Long tenantId);

    Optional<SavedCandidateComparison> findByIdAndTenantId(Long id, Long tenantId);

    boolean existsByNameAndTenantId(String name, Long tenantId);

    void deleteByComparisonIdAndTenantId(String comparisonId, Long tenantId);
}

