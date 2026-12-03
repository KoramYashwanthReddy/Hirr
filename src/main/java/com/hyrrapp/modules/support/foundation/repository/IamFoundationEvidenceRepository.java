package com.hyrrapp.modules.support.foundation.repository;

import com.hyrrapp.modules.support.foundation.entity.IamFoundationEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IamFoundationEvidenceRepository extends JpaRepository<IamFoundationEvidenceEntity, Long> {

    List<IamFoundationEvidenceEntity> findTop100ByOrderByVerifiedAtDesc();
}
