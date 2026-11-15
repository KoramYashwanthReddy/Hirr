package com.hyrrapp.common.privacy.repository;

import com.hyrrapp.common.privacy.entity.PrivacyDataCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PrivacyDataCategoryRepository extends JpaRepository<PrivacyDataCategoryEntity, Long> {
    Optional<PrivacyDataCategoryEntity> findByCategoryCode(String categoryCode);
    boolean existsByCategoryCode(String categoryCode);
}

