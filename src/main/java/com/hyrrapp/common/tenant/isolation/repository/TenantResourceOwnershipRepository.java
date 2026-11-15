package com.hyrrapp.common.tenant.isolation.repository;

import com.hyrrapp.common.tenant.isolation.entity.TenantResourceOwnershipEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TenantResourceOwnershipRepository extends JpaRepository<TenantResourceOwnershipEntity, String> {
    Optional<TenantResourceOwnershipEntity> findByResourceType(String resourceType);
}

