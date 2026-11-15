package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityFormVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QualityFormVersionRepository extends JpaRepository<QualityFormVersionEntity, Long> {

    Optional<QualityFormVersionEntity> findByVersionId(String versionId);

    Optional<QualityFormVersionEntity> findByFormIdAndVersionNumber(String formId, Integer versionNumber);

    List<QualityFormVersionEntity> findByFormIdOrderByVersionNumberDesc(String formId);
}

