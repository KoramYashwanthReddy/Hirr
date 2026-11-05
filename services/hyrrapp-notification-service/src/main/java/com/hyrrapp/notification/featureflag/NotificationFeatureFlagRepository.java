package com.hyrrapp.notification.featureflag;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationFeatureFlagRepository extends JpaRepository<NotificationFeatureFlagEntity, Long> {

    Optional<NotificationFeatureFlagEntity> findByFlagKey(String flagKey);

    boolean existsByFlagKey(String flagKey);
}

