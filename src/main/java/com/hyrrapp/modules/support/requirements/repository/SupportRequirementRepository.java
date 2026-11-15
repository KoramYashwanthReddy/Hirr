package com.hyrrapp.modules.support.requirements.repository;

import com.hyrrapp.modules.support.requirements.entity.RequirementCategory;
import com.hyrrapp.modules.support.requirements.entity.RequirementPriority;
import com.hyrrapp.modules.support.requirements.entity.RequirementStatus;
import com.hyrrapp.modules.support.requirements.entity.SupportRequirementEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRequirementRepository extends JpaRepository<SupportRequirementEntity, Long> {

    Optional<SupportRequirementEntity> findByReqId(String reqId);

    @Query("SELECT r FROM SupportRequirementEntity r WHERE " +
           "(:category IS NULL OR r.category = :category) AND " +
           "(:priority IS NULL OR r.priority = :priority) AND " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:role IS NULL OR LOWER(r.relevantActors) LIKE LOWER(CONCAT('%', :role, '%'))) AND " +
           "(:module IS NULL OR LOWER(r.primaryModule) LIKE LOWER(CONCAT('%', :module, '%'))) AND " +
           "(:query IS NULL OR (LOWER(r.reqId) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(r.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(r.description) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(r.responsibleDomain) LIKE LOWER(CONCAT('%', :query, '%')))) " +
           "ORDER BY r.id ASC")
    Page<SupportRequirementEntity> searchRequirements(
            @Param("category") RequirementCategory category,
            @Param("priority") RequirementPriority priority,
            @Param("status") RequirementStatus status,
            @Param("role") String role,
            @Param("module") String module,
            @Param("query") String query,
            Pageable pageable
    );

    long countByCategory(RequirementCategory category);

    long countByPriority(RequirementPriority priority);

    long countByStatus(RequirementStatus status);

    List<SupportRequirementEntity> findAllByOrderByIdAsc();
}

