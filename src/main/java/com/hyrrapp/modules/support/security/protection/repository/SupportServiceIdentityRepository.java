package com.hyrrapp.modules.support.security.protection.repository;

import com.hyrrapp.modules.support.security.protection.entity.SupportServiceIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportServiceIdentityRepository extends JpaRepository<SupportServiceIdentityEntity, Long>,
        JpaSpecificationExecutor<SupportServiceIdentityEntity> {

    Optional<SupportServiceIdentityEntity> findByServiceCode(String serviceCode);

    Optional<SupportServiceIdentityEntity> findByApiKeyHash(String apiKeyHash);

    List<SupportServiceIdentityEntity> findByStatus(String status);

    List<SupportServiceIdentityEntity> findByCompanyId(Long companyId);
}

