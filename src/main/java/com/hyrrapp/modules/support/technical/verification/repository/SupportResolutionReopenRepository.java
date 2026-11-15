package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportResolutionReopenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportResolutionReopenRepository extends JpaRepository<SupportResolutionReopenEntity, Long> {

    Optional<SupportResolutionReopenEntity> findByReopenReference(String reopenReference);

    List<SupportResolutionReopenEntity> findByResolutionIdOrderByCreatedAtDesc(Long resolutionId);

    long countByResolutionId(Long resolutionId);
}

