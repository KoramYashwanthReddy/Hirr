package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.SecurityRevisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecurityRevisionRepository extends JpaRepository<SecurityRevisionEntity, Long> {
    Optional<SecurityRevisionEntity> findByRevisionScopeKey(String revisionScopeKey);
    List<SecurityRevisionEntity> findByTenantIdOrderByUpdatedAtDesc(Long tenantId);
}
