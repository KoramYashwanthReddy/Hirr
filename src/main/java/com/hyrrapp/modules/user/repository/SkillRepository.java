package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillRepository extends JpaRepository<Skill, Long> {
    Optional<Skill> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);

    Optional<Skill> findBySearchKey(String searchKey);

    @Query("SELECT s FROM Skill s WHERE LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')) ORDER BY s.name ASC")
    List<Skill> searchByName(@Param("query") String query);

    @Query("SELECT s FROM Skill s WHERE s.isActive = true AND (LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(COALESCE(s.searchKey, '')) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY s.name ASC")
    List<Skill> searchActiveSkills(@Param("query") String query);

    List<Skill> findTop50ByOrderByNameAsc();

    List<Skill> findTop50ByIsActiveTrueOrderByNameAsc();

    List<Skill> findByCategoryIdAndIsActiveTrueOrderByNameAsc(Long categoryId);
}
