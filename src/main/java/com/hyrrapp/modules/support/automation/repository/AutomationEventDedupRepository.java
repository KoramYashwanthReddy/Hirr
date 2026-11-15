package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationEventDedupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AutomationEventDedupRepository extends JpaRepository<AutomationEventDedupEntity, Long> {
    Optional<AutomationEventDedupEntity> findByDedupKey(String dedupKey);
}

