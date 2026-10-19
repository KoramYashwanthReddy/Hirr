package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.RecommendationConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecommendationConfigRepository extends JpaRepository<RecommendationConfig, Long> {

    Optional<RecommendationConfig> findByCompanyId(Long companyId);

    @Query("SELECT c FROM RecommendationConfig c WHERE c.companyId IS NULL")
    Optional<RecommendationConfig> findGlobalConfig();

    boolean existsByCompanyId(Long companyId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM RecommendationConfig c WHERE c.companyId IS NULL")
    boolean existsGlobalConfig();
}
