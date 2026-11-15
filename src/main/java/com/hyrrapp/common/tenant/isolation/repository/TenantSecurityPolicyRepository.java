package com.hyrrapp.common.tenant.isolation.repository;

import com.hyrrapp.common.tenant.isolation.entity.TenantSecurityPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TenantSecurityPolicyRepository extends JpaRepository<TenantSecurityPolicyEntity, String> {
    Optional<TenantSecurityPolicyEntity> findByDefaultMode(String defaultMode);
}

