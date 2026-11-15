package com.hyrrapp.modules.support.selfservice.portal.repository;

import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceArticleMetadataEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SelfServiceArticleMetadataRepository extends JpaRepository<SelfServiceArticleMetadataEntity, Long> {
    Optional<SelfServiceArticleMetadataEntity> findByArticleId(String articleId);
    List<SelfServiceArticleMetadataEntity> findBySupportedFeatureIgnoreCase(String supportedFeature);
    List<SelfServiceArticleMetadataEntity> findByNextReviewDueAtBefore(Instant now);
}

