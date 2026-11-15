package com.hyrrapp.common.closure.repository;

import com.hyrrapp.common.closure.entity.SupportReleaseGateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportReleaseGateRepository extends JpaRepository<SupportReleaseGateEntity, String> {
    List<SupportReleaseGateEntity> findByCategory(String category);
    List<SupportReleaseGateEntity> findByPassed(Boolean passed);
}

