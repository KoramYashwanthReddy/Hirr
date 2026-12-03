package com.hyrrapp.common.contract.rolehierarchy;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface RoleHierarchyDefinitionRepository extends JpaRepository<RoleHierarchyDefinitionEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "relationships")
    @Query("select d from RoleHierarchyDefinitionEntity d where d.id = :id")
    Optional<RoleHierarchyDefinitionEntity> findForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "relationships")
    List<RoleHierarchyDefinitionEntity> findByTenantIdAndStatus(Long tenantId, RoleHierarchyModels.DefinitionStatus status);

    @EntityGraph(attributePaths = "relationships")
    List<RoleHierarchyDefinitionEntity> findByTenantIdIsNullAndStatus(RoleHierarchyModels.DefinitionStatus status);
}
