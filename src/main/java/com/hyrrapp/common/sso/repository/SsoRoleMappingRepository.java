package com.hyrrapp.common.sso.repository;

import com.hyrrapp.common.sso.entity.SsoRoleMappingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SsoRoleMappingRepository extends JpaRepository<SsoRoleMappingEntity, Long> {
    Optional<SsoRoleMappingEntity> findByMappingId(String mappingId);
    Optional<SsoRoleMappingEntity> findByConfigIdAndExternalGroupNameIgnoreCase(String configId, String externalGroupName);
    List<SsoRoleMappingEntity> findAllByConfigId(String configId);
    List<SsoRoleMappingEntity> findAllByCompanyId(Long companyId);
    boolean existsByConfigIdAndExternalGroupNameIgnoreCase(String configId, String externalGroupName);
}

