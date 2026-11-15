package com.hyrrapp.modules.support.selfservice.portal.repository;

import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceSessionSnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SelfServiceSessionSnapshotRepository extends JpaRepository<SelfServiceSessionSnapshotEntity, Long> {
    Optional<SelfServiceSessionSnapshotEntity> findBySessionId(String sessionId);
}

