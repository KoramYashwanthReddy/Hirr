package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

@Repository
public interface WebhookConfigRepository extends JpaRepository<WebhookConfig, Long> {
    List<WebhookConfig> findAllByOrderByCreatedAtDesc();

    Page<WebhookConfig> findByOwnerUserIdAndStatusNotOrderByCreatedAtDesc(Long ownerUserId, String status, Pageable pageable);

    Optional<WebhookConfig> findByIdAndOwnerUserId(Long id, Long ownerUserId);

    List<WebhookConfig> findByOwnerUserId(Long ownerUserId);

    long countByOwnerUserId(Long ownerUserId);

    List<WebhookConfig> findByStatusAndActiveTrue(String status);
}
