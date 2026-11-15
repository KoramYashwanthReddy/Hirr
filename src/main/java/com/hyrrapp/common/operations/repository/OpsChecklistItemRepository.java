package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsChecklistItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsChecklistItemRepository extends JpaRepository<OpsChecklistItemEntity, Long> {

    Optional<OpsChecklistItemEntity> findByItemId(String itemId);

    List<OpsChecklistItemEntity> findByCategory(String category);

    List<OpsChecklistItemEntity> findByStatus(String status);

    List<OpsChecklistItemEntity> findByStatusOrderByCategoryAsc(String status);
}

