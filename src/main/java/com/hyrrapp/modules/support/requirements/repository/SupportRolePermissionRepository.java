package com.hyrrapp.modules.support.requirements.repository;

import com.hyrrapp.modules.support.requirements.entity.PermissionState;
import com.hyrrapp.modules.support.requirements.entity.SupportRolePermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportRolePermissionRepository extends JpaRepository<SupportRolePermissionEntity, Long> {

    @Query("SELECT p FROM SupportRolePermissionEntity p WHERE " +
           "(:roleName IS NULL OR p.roleName = :roleName) AND " +
           "(:domain IS NULL OR p.domain = :domain) AND " +
           "(:state IS NULL OR p.permissionState = :state) " +
           "ORDER BY p.id ASC")
    List<SupportRolePermissionEntity> filterPermissions(
            @Param("roleName") String roleName,
            @Param("domain") String domain,
            @Param("state") PermissionState state
    );

    List<SupportRolePermissionEntity> findAllByOrderByIdAsc();
}

