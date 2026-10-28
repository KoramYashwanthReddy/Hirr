package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.JobScreeningCriterionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobScreeningCriterionItemRepository extends JpaRepository<JobScreeningCriterionItem, Long> {

    List<JobScreeningCriterionItem> findByCriteriaIdOrderByDisplayOrderAsc(Long criteriaId);
}
