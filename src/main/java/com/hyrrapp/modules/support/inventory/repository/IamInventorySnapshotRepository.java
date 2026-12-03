package com.hyrrapp.modules.support.inventory.repository;

import com.hyrrapp.modules.support.inventory.entity.IamInventorySnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IamInventorySnapshotRepository extends JpaRepository<IamInventorySnapshotEntity, Long> {
    Optional<IamInventorySnapshotEntity> findFirstByPublicationStatusOrderByCreatedAtDesc(String status);
    List<IamInventorySnapshotEntity> findTop25ByOrderByCreatedAtDesc();
}
