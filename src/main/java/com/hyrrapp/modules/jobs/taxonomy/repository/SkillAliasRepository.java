package com.hyrrapp.modules.jobs.taxonomy.repository;

import com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillAliasRepository extends JpaRepository<SkillAlias, Long> {

    Optional<SkillAlias> findByNormalizedAlias(String normalizedAlias);

    boolean existsByNormalizedAlias(String normalizedAlias);

    List<SkillAlias> findBySkillId(Long skillId);

    void deleteBySkillId(Long skillId);

    @Query("SELECT sa FROM SkillAlias sa WHERE sa.normalizedAlias LIKE LOWER(CONCAT('%', :query, '%'))")
    List<SkillAlias> searchAliases(@Param("query") String query);
}
