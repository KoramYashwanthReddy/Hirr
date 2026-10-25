package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.SkillMarketTrend;
import com.hyrrapp.recommendation.enums.SkillCategory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillMarketTrendRepository extends JpaRepository<SkillMarketTrend, Long> {

    List<SkillMarketTrend> findAllByOrderByDemandScoreDesc(Pageable pageable);

    List<SkillMarketTrend> findByCategoryOrderByDemandScoreDesc(SkillCategory category, Pageable pageable);

    Optional<SkillMarketTrend> findByNormalizedName(String normalizedName);

    Optional<SkillMarketTrend> findBySkillNameIgnoreCase(String skillName);
}
