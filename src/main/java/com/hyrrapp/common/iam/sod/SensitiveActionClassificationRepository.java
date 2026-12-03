package com.hyrrapp.common.iam.sod;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SensitiveActionClassificationRepository extends JpaRepository<SensitiveActionClassificationEntity, Long> {
    Optional<SensitiveActionClassificationEntity> findByActionCodeAndStatus(String actionCode, String status);
    List<SensitiveActionClassificationEntity> findAllByOrderByActionCodeAsc();
}
