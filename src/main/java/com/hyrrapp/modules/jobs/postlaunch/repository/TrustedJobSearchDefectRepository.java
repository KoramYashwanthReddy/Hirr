package com.hyrrapp.modules.jobs.postlaunch.repository;

import com.hyrrapp.modules.jobs.postlaunch.entity.TrustedJobSearchDefectEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TrustedJobSearchDefectRepository extends JpaRepository<TrustedJobSearchDefectEntity, Long> {

    Optional<TrustedJobSearchDefectEntity> findByDefectRef(String defectRef);

    Page<TrustedJobSearchDefectEntity> findByStatus(DefectStatus status, Pageable pageable);

    Page<TrustedJobSearchDefectEntity> findByCategory(DefectCategory category, Pageable pageable);

    Page<TrustedJobSearchDefectEntity> findBySeverity(DefectSeverity severity, Pageable pageable);

    long countByStatus(DefectStatus status);

    long countBySeverity(DefectSeverity severity);
}

