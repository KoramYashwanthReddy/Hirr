package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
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
public interface CompanyRelationshipRepository extends JpaRepository<CompanyRelationshipEntity, Long> {

    Optional<CompanyRelationshipEntity> findByRelationshipId(String relationshipId);

    Optional<CompanyRelationshipEntity> findByCompanyId(Long companyId);

    boolean existsByCompanyId(Long companyId);

    List<CompanyRelationshipEntity> findByAssignedOwnerId(Long assignedOwnerId);

    @Query("SELECT r FROM CompanyRelationshipEntity r WHERE " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.companyName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.relationshipId) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(r.relationshipSummary, '')) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR r.relationshipStatus = :status) AND " +
           "(:segment IS NULL OR :segment = '' OR r.segment = :segment) AND " +
           "(:health IS NULL OR :health = '' OR r.healthStatus = :health) AND " +
           "(:priority IS NULL OR :priority = '' OR r.priority = :priority) AND " +
           "(:ownerId IS NULL OR r.assignedOwnerId = :ownerId)")
    Page<CompanyRelationshipEntity> searchRelationships(
            @Param("query") String query,
            @Param("status") String status,
            @Param("segment") String segment,
            @Param("health") String health,
            @Param("priority") String priority,
            @Param("ownerId") Long ownerId,
            Pageable pageable);

    long countByRelationshipStatus(String status);

    long countByHealthStatus(String healthStatus);

    long countBySegment(String segment);

    long countByPriority(String priority);

    long countByAssignedOwnerIdIsNull();

    @Query("SELECT COUNT(r) FROM CompanyRelationshipEntity r WHERE r.nextFollowUpAt IS NOT NULL AND r.nextFollowUpAt < :now")
    long countOverdueFollowUps(@Param("now") LocalDateTime now);

    List<CompanyRelationshipEntity> findTop10ByOrderByUpdatedAtDesc();
}

