package com.hyrrapp.modules.support.security.protection.repository;

import com.hyrrapp.modules.support.security.protection.entity.SupportWebhookEndpointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWebhookEndpointRepository extends JpaRepository<SupportWebhookEndpointEntity, Long> {

    Optional<SupportWebhookEndpointEntity> findByEndpointId(String endpointId);

    List<SupportWebhookEndpointEntity> findByCompanyId(Long companyId);

    List<SupportWebhookEndpointEntity> findByStatus(String status);
}

