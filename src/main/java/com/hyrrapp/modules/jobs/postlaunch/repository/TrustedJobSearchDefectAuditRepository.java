package com.hyrrapp.modules.jobs.postlaunch.repository;

import com.hyrrapp.modules.jobs.postlaunch.entity.TrustedJobSearchDefectAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustedJobSearchDefectAuditRepository extends JpaRepository<TrustedJobSearchDefectAuditEntity, Long> {

    List<TrustedJobSearchDefectAuditEntity> findByDefectIdOrderByCreatedAtDesc(Long defectId);
}

