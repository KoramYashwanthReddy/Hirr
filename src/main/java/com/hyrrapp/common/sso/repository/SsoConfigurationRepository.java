package com.hyrrapp.common.sso.repository;

import com.hyrrapp.common.sso.entity.SsoConfigurationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SsoConfigurationRepository extends JpaRepository<SsoConfigurationEntity, Long> {
    Optional<SsoConfigurationEntity> findByConfigId(String configId);
    Optional<SsoConfigurationEntity> findByCompanyId(Long companyId);
    Optional<SsoConfigurationEntity> findByCorporateDomain(String corporateDomain);
    Optional<SsoConfigurationEntity> findByCompanyIdAndCorporateDomain(Long companyId, String corporateDomain);
    List<SsoConfigurationEntity> findAllByCompanyId(Long companyId);
    List<SsoConfigurationEntity> findAllByStatus(String status);
    boolean existsByCompanyIdAndCorporateDomain(Long companyId, String corporateDomain);
    boolean existsByCorporateDomain(String corporateDomain);
}

