package com.hyrrapp.common.observability.repository;

import com.hyrrapp.common.observability.entity.SupportAlertLifecycleEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportAlertLifecycleEventRepository extends JpaRepository<SupportAlertLifecycleEventEntity, Long> {

    List<SupportAlertLifecycleEventEntity> findByAlertIdOrderByCreatedAtDesc(String alertId);

    List<SupportAlertLifecycleEventEntity> findTop50ByOrderByCreatedAtDesc();
}

