package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityFormEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QualityFormRepository extends JpaRepository<QualityFormEntity, Long> {

    Optional<QualityFormEntity> findByFormId(String formId);

    boolean existsByFormId(String formId);

    List<QualityFormEntity> findByStatus(String status);

    List<QualityFormEntity> findByApplicableCategoryAndStatus(String applicableCategory, String status);
}

