package com.hyrrapp.common.tenant.isolation.repository;

import com.hyrrapp.common.tenant.isolation.entity.TenantCrossCompanyAuthEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TenantCrossCompanyAuthRepository extends JpaRepository<TenantCrossCompanyAuthEntity, String> {
    List<TenantCrossCompanyAuthEntity> findByTargetCompanyIdAndStatus(Long targetCompanyId, String status);
    List<TenantCrossCompanyAuthEntity> findByGrantedUserIdAndStatus(Long grantedUserId, String status);
    Optional<TenantCrossCompanyAuthEntity> findBySourceCompanyIdAndTargetCompanyIdAndGrantedUserIdAndStatus(
            Long sourceCompanyId, Long targetCompanyId, Long grantedUserId, String status);
}

